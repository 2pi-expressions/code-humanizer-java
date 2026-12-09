// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.FileStatistics;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.RepairException;
import com.twopiexpressions.humanizer.java.engine.RepairResult;
import com.twopiexpressions.humanizer.java.engine.RepairScope;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Settings;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.engine.rules.LongLines;
import com.twopiexpressions.humanizer.java.engine.rules.Whitespace;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.ReadOptions;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Syntax;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Checks or repairs a set of Java files with the engine: the work behind every front end, the command line and the
 * Gradle plugin alike, so that they read, configure, and report the same way.
 *
 * <p>All files of one run share one configuration. When the maximum line length is {@code auto}, it is chosen from the
 * statistics of all the files of the run that can be read, as the code statistics design requires, so a run should
 * cover a whole code base rather than one file at a time.
 *
 * <p>A file that the source model declines, such as one javac cannot parse, is reported and left alone; so is one whose
 * repair fails, which is a defect of the engine. Neither stops the run.
 */
public final class Runner {

    /**
     * The rules that the engine's one indentation rule reports under.
     */
    private static final Set<String> INDENTATION = Set.of(
        "block-indentation", "closing-marker-indentation", "continuation-indentation"
    );

    /**
     * Whether a run only reports, or also repairs.
     */
    public enum Mode {
        /**
         * Report findings; change nothing.
         */
        CHECK,

        /**
         * Repair what can be repaired, write the results, and report what is left.
         */
        REPAIR,

        /**
         * Apply the repair rules and normalize optional operator spacing.
         */
        FORMAT,
    }

    /**
     * One file to process.
     *
     * @param file the file
     * @param root the directory its relative path is taken from, for writing results elsewhere
     * @param display the path reports show, as javac would show it: as the user wrote it, or absolute
     */
    public record Input(Path file, Path root, String display) {

        /**
         * An input whose reports show its path relative to its root.
         *
         * @param file the file
         * @param root the directory its relative path is taken from
         */
        public Input(Path file, Path root) {
            this(file, root, root.relativize(file).toString().replace('\\', '/'));
        }

        /**
         * The file's path relative to its root, as reports show it and as results written elsewhere mirror it.
         *
         * @return the relative path
         */
        public Path relative() {
            return root.relativize(file);
        }
    }

    /**
     * What a run does.
     *
     * @param mode
     *     check or repair
     *
     * @param inputs
     *     the files
     *
     * @param settings
     *     the settings by the contract's names; the defaults apply to the others
     *
     * @param sourceLevel
     *     the Java source level to read the files at, or 0 for the level of the JDK that runs
     *
     * @param charset
     *     the files' encoding
     *
     * @param rules
     *     the identifiers of the only rules to run, or empty for all
     *
     * @param skipRules
     *     the identifiers of rules not to run
     *
     * @param outputDirectory
     *     where a repair writes each file, under its relative path, or {@code null} to write files in place. Every
     *     input is written there, changed or not, so that the directory mirrors the inputs.
     *
     * @param selection
     *     the changed lines to work on, or {@code null} to work on entire files
     */
    public record Request(
        Mode mode,
        List<Input> inputs,
        Map<String, String> settings,
        int sourceLevel,
        Charset charset,
        Set<String> rules,
        Set<String> skipRules,
        Path outputDirectory,
        ChangeSelection selection
    ) {

        /**
         * A whole-file request with explicit settings and output.
         *
         * @param mode check or repair
         * @param inputs the files
         * @param settings the settings by the contract's names; the defaults apply to the others
         * @param sourceLevel the Java source level to read the files at, or 0 for the level of the JDK that runs
         * @param charset the files' encoding
         * @param rules the identifiers of the only rules to run, or empty for all
         * @param skipRules the identifiers of rules not to run
         * @param outputDirectory where a repair writes each file, or {@code null} to write files in place
         */
        public Request(
            Mode mode,
            List<Input> inputs,
            Map<String, String> settings,
            int sourceLevel,
            Charset charset,
            Set<String> rules,
            Set<String> skipRules,
            Path outputDirectory
        ) {
            this(mode, inputs, settings, sourceLevel, charset, rules, skipRules, outputDirectory, null);
        }

        /**
         * A request with the defaults: UTF-8, the running JDK's level, every rule, and results written in place.
         *
         * @param mode check or repair
         * @param inputs the files
         * @param settings the settings by name
         *
         * @return the request
         */
        public static Request of(Mode mode, List<Input> inputs, Map<String, String> settings) {
            return new Request(mode, inputs, settings, 0, StandardCharsets.UTF_8, Set.of(), Set.of(), null);
        }
    }

    /**
     * What a run did with one file.
     *
     * @param input
     *     the file
     *
     * @param declined
     *     why the source model declined the file, or {@code null} when it read it
     *
     * @param diagnostic
     *     a positioned parse error, if available
     *
     * @param failure
     *     why repairing the file failed, or {@code null}; a failure is a defect of the engine
     *
     * @param changed
     *     whether repair changed the file
     *
     * @param repairedBy
     *     the rules whose repairs changed it
     *
     * @param findings
     *     the findings of a check, or the findings left after a repair
     *
     * @param text
     *     the text the findings refer to: the input's for a check, the repaired one's after a repair, or {@code null}
     *     when the file was not read
     */
    public record FileResult(
        Input input,
        String declined,
        Outcome.Diagnostic diagnostic,
        String failure,
        boolean changed,
        Set<String> repairedBy,
        List<Finding> findings,
        String text
    ) {
    }

    /**
     * What a run did.
     *
     * @param mode check or repair
     * @param maxLineLength the maximum line length the run used, chosen from the files when {@code auto}
     * @param files each file's result, in the order of the inputs
     */
    public record Result(Mode mode, int maxLineLength, List<FileResult> files) {

        /**
         * The number of findings, reported by a check or left by a repair.
         *
         * @return the count
         */
        public int findings() {
            return files.stream().mapToInt(file -> file.findings().size()).sum();
        }

        /**
         * The number of findings that repair can fix.
         *
         * @return the count
         */
        public int repairable() {
            return (int) files.stream().flatMap(file -> file.findings().stream()).filter(Finding::repairable).count();
        }

        /**
         * The number of files the source model declined.
         *
         * @return the count
         */
        public int declined() {
            return (int) files.stream().filter(file -> file.declined() != null).count();
        }

        /**
         * The number of files whose repair failed.
         *
         * @return the count
         */
        public int failed() {
            return (int) files.stream().filter(file -> file.failure() != null).count();
        }

        /**
         * The number of files that repair changed.
         *
         * @return the count
         */
        public int changed() {
            return (int) files.stream().filter(FileResult::changed).count();
        }
    }

    /**
     * Not instantiable: static members only.
     */
    private Runner() {
        // Static members only.
    }

    /**
     * The Java files under some paths: a file is taken as it is, and a directory is searched for {@code .java} files,
     * skipping directories whose names begin with a dot, such as {@code .git}.
     *
     * @param paths
     *     files and directories
     *
     * @param excludes
     *     glob patterns, matched against each file's path relative to the directory it was found in, such as
     *     {@code **}{@code /generated/**}; a file given directly is never excluded
     *
     * @return
     *     the inputs, sorted by path within each directory
     *
     * @throws IOException
     *     when a directory cannot be read
     *
     * @throws IllegalArgumentException
     *     when a path does not exist
     */
    public static List<Input> collect(List<Path> paths, List<String> excludes) throws IOException {
        List<PathMatcher> matchers = new ArrayList<>();
        for (String pattern : excludes) {
            matchers.add(FileSystems.getDefault().getPathMatcher("glob:" + pattern));
        }
        List<Input> inputs = new ArrayList<>();
        for (Path path : paths) {
            Path absolute = path.toAbsolutePath().normalize();
            if (Files.isRegularFile(absolute)) {
                inputs.add(new Input(absolute, absolute.getParent(), path.toString().replace('\\', '/')));
            } else if (Files.isDirectory(absolute)) {
                TreeSet<Path> found = new TreeSet<>();
                Files.walkFileTree(
                    absolute,
                    new SimpleFileVisitor<>() {
                        @Override
                        public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
                            return (
                                !directory.equals(absolute) && directory.getFileName().toString().startsWith(".")
                                ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE
                            );
                        }

                        @Override
                        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                            Path relative = absolute.relativize(file);
                            // A symbolic link found in a tree is not followed: it can name a file outside the tree,
                            // which the user did not ask to change. A link named on the command line is followed.
                            if (
                                attributes.isRegularFile() && file.toString().endsWith(".java")
                                && matchers.stream().noneMatch(
                                    matcher -> matcher.matches(relative)
                                )
                            ) {
                                found.add(file);
                            }
                            return FileVisitResult.CONTINUE;
                        }
                    }
                );
                for (Path file : found) {
                    inputs.add(
                        new Input(file, absolute, path.resolve(absolute.relativize(file)).toString().replace('\\', '/'))
                    );
                }
            } else {
                throw new IllegalArgumentException("No such file or directory: " + path);
            }
        }
        return inputs;
    }

    /**
     * The identifiers of the rules a run can select: the standard rules, with the three that the indentation rule
     * reports under in place of its own.
     *
     * @return the identifiers, in the order the rules run
     */
    public static Set<String> ruleIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (Rule rule : Rules.standard()) {
            if (rule.id().equals("indentation")) {
                ids.addAll(List.of("block-indentation", "closing-marker-indentation", "continuation-indentation"));
            } else {
                ids.add(rule.id());
            }
        }
        return ids;
    }

    /**
     * The configuration a run over some files uses: the defaults and the settings, with the maximum line length chosen
     * from the files' statistics when it is {@code auto}.
     *
     * @param settings the settings by name
     * @param inputs the files
     * @param sourceLevel the source level, or 0 for the running JDK's
     * @param charset the files' encoding
     *
     * @return the configuration, with a resolved maximum line length
     *
     * @throws IOException when a file cannot be read
     */
    public static Configuration configuration(
        Map<String, String> settings, List<Input> inputs, int sourceLevel, Charset charset
    )
    throws IOException {
        Configuration base = Settings.configuration(settings);
        if (!base.isAutomaticLineLength()) {
            return base;
        }
        List<SourceModel> models = new ArrayList<>();
        for (Input input : inputs) {
            Outcome outcome = read(input, sourceLevel, charset);
            models.add(outcome instanceof Outcome.Read read ? read.model() : null);
        }
        return resolve(base, inputs, models);
    }

    private static Outcome read(Input input, int sourceLevel, Charset charset) throws IOException {
        return read(input, Files.readAllBytes(input.file()), sourceLevel, charset);
    }

    private static Outcome read(Input input, byte[] bytes, int sourceLevel, Charset charset) {
        ReadOptions options = ReadOptions.of(input.file().getFileName().toString()).withCharset(charset);
        if (sourceLevel > 0) {
            options = options.withSourceLevel(sourceLevel);
        }
        return Syntax.read(bytes, options);
    }

    private static Configuration resolve(Configuration base, List<Input> inputs, List<SourceModel> models) {
        return base.isAutomaticLineLength() ? base.resolved(measure(base, inputs, models).automaticLimit()) : base;
    }

    private static CodeStatistics measure(Configuration base, List<Input> inputs, List<SourceModel> models) {
        List<FileStatistics> statistics = new ArrayList<>();
        for (int i = 0; i < models.size(); i++) {
            if (models.get(i) != null) {
                statistics.add(FileStatistics.of(inputs.get(i).display(), new Layout(models.get(i), base)));
            }
        }
        return CodeStatistics.of(statistics);
    }

    /**
     * Statistics with the file count and the same rule selection and limit as a check.
     *
     * @param widths the line-length measurements of the files that were read
     * @param declined the number of selected files that could not be read
     * @param limit the maximum line length a check would apply, chosen automatically or configured
     * @param lineLengthEnabled whether the selected rules include the line-length rule
     */
    public record Statistics(CodeStatistics widths, int declined, int limit, boolean lineLengthEnabled) {

        /**
         * Renders the report with the supplied heading.
         *
         * @param title the report's title
         *
         * @return the report as text
         */
        public String report(String title) {
            return widths.report(title, declined, limit, lineLengthEnabled);
        }

        /**
         * Renders the same statistics in the requested presentation.
         *
         * @param title the report's title
         * @param format the presentation to use
         *
         * @return the report
         */
        public String report(String title, CodeStatistics.Format format) {
            return widths.report(title, declined, limit, lineLengthEnabled, format);
        }
    }

    /**
     * Analyzes the selected files with the check's parser and line-length policy.
     *
     * @param inputs the files to measure
     * @param settings the run's settings, which select the rules, source level, encoding and line-length policy
     *
     * @return the measurements, the number of files that could not be read, and the applicable limit
     *
     * @throws IOException when a file cannot be read
     */
    public static Statistics statistics(List<Input> inputs, RunSettings settings) throws IOException {
        Configuration base = Settings.configuration(settings.formatting());
        boolean lineLength = enabledRuleIds(settings.rules(), settings.skipRules()).contains("line-length");
        List<SourceModel> models = new ArrayList<>();
        int declined = 0;
        for (Input input : inputs) {
            if (read(input, settings.sourceLevel(), settings.encoding()) instanceof Outcome.Read read) {
                models.add(read.model());
            } else {
                models.add(null);
                declined++;
            }
        }
        CodeStatistics statistics = measure(base, inputs, models);
        return new Statistics(
            statistics,
            declined,
            base.isAutomaticLineLength() ? statistics.automaticLimit() : base.maxLineLength(),
            lineLength
        );
    }

    /**
     * Runs a request.
     *
     * @param request what to do
     *
     * @return what was done
     *
     * @throws IOException when a file cannot be read or written
     * @throws IllegalArgumentException when a setting or a rule identifier is not valid
     */
    public static Result run(Request request) throws IOException {
        if (request.mode() != Mode.CHECK) {
            // Two names for one file would be repaired twice, the second write discarding the first; checking before
            // any write keeps a refused run from changing anything.
            requireDistinctFiles(
                request.inputs().stream().map(Input::file).distinct().toList(), "Two inputs are the same file: "
            );
            if (request.outputDirectory() != null) {
                validateOutput(request);
            }
        }
        Configuration base = Settings.configuration(request.settings());
        List<Rule> rules = select(request.rules(), request.skipRules(), request.mode() == Mode.FORMAT);
        ChangeSelection selection = request.selection();
        boolean partial = selection != null && selection.partial();
        if (partial) {
            selection.validateInputs(request.inputs());
        }
        List<ReadFile> files = readAll(request, partial ? selection : null);
        Configuration config = resolve(
            base, files.stream().map(ReadFile::input).toList(), files.stream().map(ReadFile::model).toList()
        );
        Engine engine = new Engine(config, rules);
        List<FileResult> results = new ArrayList<>();
        for (ReadFile file : files) {
            results.add(process(request, engine, config, file, partial ? selection : null));
        }
        return new Result(request.mode(), config.maxLineLength(), results);
    }

    /**
     * One file a run reads.
     *
     * @param input the file
     * @param original its bytes as read
     * @param mask the changed lines when only changes are processed, or {@code null} for the whole file
     * @param model its source model, or {@code null} when it could not be read as Java
     * @param declined why it could not be read, or {@code null} when it was read
     */
    private record ReadFile(
        Input input, byte[] original, BitSet mask, SourceModel model, Outcome.Declined declined
    ) {
    }

    /**
     * Reads each requested file once. A file whose selection holds no changed line is written to the output
     * directory unchanged and not read further.
     *
     * @param request what to do
     * @param selection the selection of changed lines, or {@code null} to process whole files
     *
     * @return the files read, in request order
     *
     * @throws IOException when a file cannot be read or written
     */
    private static List<ReadFile> readAll(Request request, ChangeSelection selection) throws IOException {
        List<ReadFile> files = new ArrayList<>();
        Set<Path> scheduled = new LinkedHashSet<>();
        for (Input input : request.inputs()) {
            if (!scheduled.add(input.file().toAbsolutePath().normalize())) {
                continue;
            }
            byte[] original = Files.readAllBytes(input.file());
            BitSet mask = selection != null ? selection.changed(input, original, request.charset()) : null;
            if (mask != null && mask.isEmpty()) {
                write(request, input, original, null);
                continue;
            }
            Outcome outcome = read(input, original, request.sourceLevel(), request.charset());
            files.add(new ReadFile(
                input,
                original,
                mask,
                outcome instanceof Outcome.Read read ? read.model() : null,
                outcome instanceof Outcome.Declined refused ? refused : null
            ));
        }
        return files;
    }

    /**
     * Checks or repairs one file and writes its result: the repaired bytes, or the original ones when it could not
     * be read or repaired.
     *
     * @param request what to do
     * @param engine the engine with the run's rules and resolved configuration
     * @param config the resolved configuration
     * @param file the file
     * @param selection the selection of changed lines, or {@code null} to process whole files
     *
     * @return the file's result
     *
     * @throws IOException when the file cannot be written
     */
    private static FileResult process(
        Request request, Engine engine, Configuration config, ReadFile file, ChangeSelection selection
    ) throws IOException {
        Input input = file.input();
        SourceModel model = file.model();
        if (model == null) {
            write(request, input, file.original(), null);
            Outcome.Declined refusal = file.declined();
            return new FileResult(
                input, refusal.reason(), refusal.diagnostic(), null, false, Set.of(), List.of(), null
            );
        }
        RepairScope scope = (
            selection != null ? selection.scope(new Layout(model, config), file.mask(), request.mode()) : null
        );
        if (request.mode() == Mode.CHECK) {
            return new FileResult(input, null, null, null, false, Set.of(), check(engine, model, scope), model.text());
        }
        try {
            RepairResult repair = engine.repair(model, scope);
            write(request, input, file.original(), repair.changed() ? repair.model().bytes() : null);
            return new FileResult(
                input,
                null,
                null,
                null,
                repair.changed(),
                repair.repairedRules(),
                repair.remaining(),
                repair.model().text()
            );
        } catch (RepairException e) {
            write(request, input, file.original(), null);
            return new FileResult(
                input, null, null, e.getMessage(), false, Set.of(), check(engine, model, scope), model.text()
            );
        }
    }

    private static List<Finding> check(Engine engine, SourceModel model, RepairScope scope) {
        return scope == null ? engine.check(model) : engine.check(model, scope);
    }

    /**
     * Writes a repair's result: the new bytes in place, or, with an output directory, the new bytes or the unchanged
     * input under the file's relative path there. A check writes nothing.
     *
     * @param request the run's request
     * @param input the input
     * @param original the file's bytes when it was read
     * @param repaired the new bytes, or null when no edit was made
     *
     * @throws IOException when a file cannot be read or written
     */
    private static void write(Request request, Input input, byte[] original, byte[] repaired) throws IOException {
        if (request.mode() == Mode.CHECK) {
            return;
        }
        if (request.outputDirectory() == null) {
            if (repaired != null) {
                if (
                    request.selection() != null && request.selection().partial() && Files.isSymbolicLink(input.file())
                ) {
                    throw new IOException("Changed-line repair requires a regular working file: " + input.file());
                }
                if (!Arrays.equals(original, Files.readAllBytes(input.file()))) {
                    throw new IOException("Source changed during Humanizer run: " + input.file());
                }
                Files.write(input.file(), repaired);
            }
            return;
        }
        Path target = request.outputDirectory().resolve(input.relative());
        Files.createDirectories(target.getParent());
        Files.write(target, repaired == null ? original : repaired);
    }

    private static void validateOutput(Request request) throws IOException {
        Set<Path> sources = new LinkedHashSet<>();
        for (Input input : request.inputs()) {
            sources.add(input.file().toRealPath());
            Path baseline = request.selection() == null ? null : request.selection().baselineFile(input);
            if (baseline != null && Files.exists(baseline)) {
                sources.add(baseline.toRealPath());
            }
        }
        Path destination = resolveExisting(request.outputDirectory().toAbsolutePath().normalize());
        if (request.selection() != null && request.selection().overlapsBaselineTree(destination)) {
            throw new IllegalArgumentException("Repair output overlaps the baseline tree: " + destination);
        }
        Set<Path> targets = new LinkedHashSet<>();
        for (Input input : request.inputs()) {
            Path target = resolveExisting(destination.resolve(input.relative()).normalize());
            if (
                !target.startsWith(destination) || sources.contains(target)
                || Files.exists(target) && sources.stream().anyMatch(source -> sameFile(target, source))
            ) {
                throw new IllegalArgumentException("Repair output overlaps the input sources: " + target);
            }
            if (!targets.add(target)) {
                throw new IllegalArgumentException("Several inputs map to the same repair output: " + target);
            }
        }
        requireDistinctFiles(targets, "Two repair outputs are the same file: ");
    }

    /**
     * Refuses existing files that are one file under several names, such as hard links.
     *
     * @param files the files; those that do not exist yet are distinct by their distinct paths
     * @param message the start of the refusal, followed by the two names
     *
     * @throws IOException when a file's attributes cannot be read
     */
    private static void requireDistinctFiles(Collection<Path> files, String message) throws IOException {
        Map<Object, Path> seen = new HashMap<>();
        for (Path file : files) {
            if (!Files.exists(file)) {
                continue;
            }
            Object key = Files.readAttributes(file, BasicFileAttributes.class).fileKey();
            Path earlier = seen.putIfAbsent(key == null ? file.toRealPath() : key, file);
            if (earlier != null) {
                throw new IllegalArgumentException(message + earlier + " and " + file);
            }
        }
    }

    /**
     * Refuses a report file that would overwrite a file the run reads or writes: an input, its baseline, its repair
     * output or the settings file, under any name, including a symbolic or hard link to one of them.
     *
     * @param report the report file
     * @param inputs the run's inputs
     * @param outputDirectory where a repair writes each file, or {@code null} for in place or no writing
     * @param selection the changed lines worked on, or {@code null} for entire files
     * @param settingsFile the settings file that was read, or {@code null}
     *
     * @throws IOException when a path cannot be resolved
     */
    public static void requireReportApart(
        Path report, List<Input> inputs, Path outputDirectory, ChangeSelection selection, Path settingsFile
    ) throws IOException {
        List<Path> kept = new ArrayList<>();
        for (Input input : inputs) {
            kept.add(input.file());
            Path baseline = selection == null ? null : selection.baselineFile(input);
            if (baseline != null) {
                kept.add(baseline);
            }
            if (outputDirectory != null) {
                kept.add(outputDirectory.resolve(input.relative()));
            }
        }
        if (settingsFile != null) {
            kept.add(settingsFile);
        }
        Path target = resolveExisting(report.toAbsolutePath().normalize());
        for (Path path : kept) {
            Path resolved = resolveExisting(path.toAbsolutePath().normalize());
            if (
                target.equals(resolved)
                || Files.exists(target) && Files.exists(resolved) && sameFile(target, resolved)
            ) {
                throw new IllegalArgumentException("The report would overwrite a file of the run: " + path);
            }
        }
    }

    private static boolean sameFile(Path first, Path second) {
        try {
            return Files.isSameFile(first, second);
        } catch (IOException error) {
            // Defensive path: The caller checked that both paths exist. A file removed or made unreadable before the
            // comparison stops the run as an I/O failure rather than risk writing over an input.
            throw new java.io.UncheckedIOException(error);
        }
    }

    private static Path resolveExisting(Path path) throws IOException {
        if (Files.exists(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            return path.toRealPath();
        }
        return resolveExisting(path.getParent()).resolve(path.getFileName());
    }

    /**
     * The rules for a run, including passes specific to explicit formatting.
     *
     * @param only the identifiers of the only rules to run, or none for all
     * @param skip the identifiers of rules not to run
     * @param formatting whether to normalize source that already satisfies the ordinary rules
     */
    private static List<Rule> select(Set<String> only, Set<String> skip, boolean formatting) {
        Set<String> enabled = enabledRuleIds(only, skip);
        List<Rule> rules = new ArrayList<>();
        if (formatting && enabled.contains(Whitespace.REQUIRED)) {
            rules.add(Whitespace.formattingRule());
        }
        for (Rule rule : Rules.standard()) {
            Set<String> ids = rule.id().equals("indentation") ? INDENTATION : Set.of(rule.id());
            if (enabled.containsAll(ids)) {
                if (formatting && rule.id().equals(LongLines.LENGTH)) {
                    rules.add(LongLines.formattingRule());
                }
                rules.add(rule);
            } else if (ids.stream().anyMatch(enabled::contains)) {
                rules.add(new Rule() {
                    @Override
                    public String id() {
                        return rule.id();
                    }

                    @Override
                    public List<Violation> check(Layout layout) {
                        return rule.check(layout).stream().filter(
                            violation -> enabled.contains(violation.finding().rule())
                        ).toList();
                    }
                });
            }
        }
        return rules;
    }

    /**
     * Validates rule IDs and returns the enabled diagnostics in rule order.
     *
     * @param only the IDs of the only rules to enable, or empty for all
     * @param skip the IDs of rules to disable
     *
     * @return the enabled rule IDs
     *
     * @throws IllegalArgumentException when either set names an unknown rule
     */
    static Set<String> enabledRuleIds(Set<String> only, Set<String> skip) {
        Set<String> known = ruleIds();
        Set<String> unknown = new TreeSet<>();
        for (String id : only) {
            if (!known.contains(id)) {
                unknown.add(id);
            }
        }
        for (String id : skip) {
            if (!known.contains(id)) {
                unknown.add(id);
            }
        }
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException(
                "Unknown rule" + (unknown.size() == 1 ? " " : "s ") + String.join(", ", unknown)
                + "; the rules are " + String.join(", ", known)
            );
        }
        if (!only.isEmpty()) {
            known.retainAll(only);
        }
        known.removeAll(skip);
        return known;
    }

    /**
     * Creates an engine with the same rule selection as a check or repair.
     *
     * @param config the formatting configuration
     * @param settings the run's settings, whose rule selection the engine applies
     *
     * @return the engine
     */
    static Engine engine(Configuration config, RunSettings settings) {
        return new Engine(config, select(settings.rules(), settings.skipRules(), false));
    }
}
