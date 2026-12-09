// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import com.twopiexpressions.humanizer.java.cli.ChangeSelection;
import com.twopiexpressions.humanizer.java.cli.ConfigFile;
import com.twopiexpressions.humanizer.java.cli.Reports;
import com.twopiexpressions.humanizer.java.cli.RunSettings;
import com.twopiexpressions.humanizer.java.cli.Runner;
import com.twopiexpressions.humanizer.java.cli.Skill;
import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.workers.WorkAction;
import org.gradle.workers.WorkParameters;

/**
 * Runs the engine over a task's sources in a worker process, on the JDK the plugin chose, since reading Java needs a
 * javac at least as new as the source level, which the JVM that runs Gradle may not be. It writes the text and JSON
 * reports and a summary, which the task reads back to decide whether the build fails.
 */
public abstract class HumanizerWork implements WorkAction<HumanizerWork.Parameters> {

    /**
     * What the worker gets from the task. Only values that cross a process boundary: files, strings, and numbers.
     */
    public interface Parameters extends WorkParameters {

        /**
         * Check or repair, as a {@link Runner.Mode} name.
         *
         * @return the mode
         */
        Property<String> getMode();

        /**
         * The source files.
         *
         * @return the files
         */
        ConfigurableFileCollection getFiles();

        /**
         * The Gradle build root for diagnostic paths, or the Java project directory for skill generation.
         *
         * @return the directory
         */
        DirectoryProperty getRoot();

        /**
         * The settings file, if any.
         *
         * @return the file
         */
        RegularFileProperty getConfigFile();

        /**
         * The settings that win over the file.
         *
         * @return the settings
         */
        MapProperty<String, String> getSettings();

        /**
         * The source level.
         *
         * @return the level
         */
        Property<Integer> getSourceLevel();

        /**
         * The Java project's directory for skill generation.
         */
        DirectoryProperty getProjectDirectory();

        /**
         * Output directory for a repair preview.
         */
        DirectoryProperty getOutputDirectory();

        /**
         * Whether to omit diagnostic explanations in the text report.
         */
        Property<Boolean> getBrief();

        /**
         * The Gradle path prefix when this work generates a skill.
         */
        Property<String> getTaskPrefix();

        /**
         * The qualified repair task to mention in diagnostics.
         */
        Property<String> getRepairTaskPath();

        /**
         * Explicit per-file line ranges.
         */
        ListProperty<String> getLineRanges();

        /**
         * Explicit before=after file pairs.
         */
        ListProperty<String> getComparisons();

        /**
         * Where the text report goes.
         *
         * @return the file
         */
        RegularFileProperty getTextReport();

        /**
         * The format of the statistics report.
         *
         * @return the format
         */
        Property<CodeStatistics.Format> getStatisticsFormat();

        /**
         * Where the JSON report goes.
         *
         * @return the file
         */
        RegularFileProperty getJsonReport();

        /**
         * Where the summary goes, as Java properties.
         *
         * @return the file
         */
        RegularFileProperty getSummary();
    }

    /**
     * Runs the engine and writes the reports and the summary.
     */
    @Override
    public void execute() {
        Parameters parameters = getParameters();
        try {
            Path root = parameters.getRoot().get().getAsFile().toPath();
            String mode = parameters.getMode().get();
            if (mode.equals("SKILL")) {
                Skill.installForBuild(
                    root,
                    parameters.getProjectDirectory().get().getAsFile().toPath(),
                    "./gradlew " + parameters.getTaskPrefix().get()
                );
                return;
            }
            List<Runner.Input> inputs = inputs(parameters, root);
            RunSettings effective = effectiveSettings(parameters);
            if (mode.equals("STATISTICS")) {
                write(
                    parameters.getTextReport(),
                    Runner.statistics(inputs, effective).report("Line lengths", parameters.getStatisticsFormat().get())
                );
                return;
            }
            ChangeSelection selection = new ChangeSelection(
                effective.changes(),
                parameters.getProjectDirectory().get().getAsFile().toPath(),
                parameters.getLineRanges().get(),
                comparisons(parameters)
            );
            Runner.Result result = Runner.run(new Runner.Request(
                Runner.Mode.valueOf(mode),
                inputs,
                effective.formatting(),
                effective.sourceLevel(),
                effective.encoding(),
                effective.rules(),
                effective.skipRules(),
                parameters.getOutputDirectory().getAsFile().map(File::toPath).getOrNull(),
                selection
            ));
            write(
                parameters.getTextReport(),
                Reports.text(
                    result, parameters.getBrief().get(), "run ./gradlew " + parameters.getRepairTaskPath().get()
                )
            );
            write(parameters.getJsonReport(), Reports.json(result));
            writeSummary(parameters.getSummary(), result);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The files to process, in path order, each named relative to the build root when it lies inside it and by its
     * absolute path otherwise.
     *
     * @param parameters the work's parameters
     * @param root the build root
     *
     * @return the inputs
     */
    private static List<Runner.Input> inputs(Parameters parameters, Path root) {
        List<Runner.Input> inputs = new ArrayList<>();
        for (File file : parameters.getFiles().getFiles()) {
            Path path = file.toPath().toAbsolutePath();
            inputs.add(
                path.startsWith(root) ? new Runner.Input(path, root)
                : new Runner.Input(path, path.getParent(), path.toString().replace('\\', '/'))
            );
        }
        inputs.sort((a, b) -> a.file().compareTo(b.file()));
        return inputs;
    }

    /**
     * Merges the settings: the settings file's first, then the build's, which win.
     *
     * @param parameters the work's parameters
     *
     * @return the settings in effect
     *
     * @throws IOException when the settings file cannot be read
     */
    private static RunSettings effectiveSettings(Parameters parameters) throws IOException {
        Map<String, String> settings = new LinkedHashMap<>();
        if (parameters.getConfigFile().isPresent()) {
            settings.putAll(ConfigFile.read(parameters.getConfigFile().get().getAsFile().toPath()));
        }
        settings.putAll(parameters.getSettings().get());
        return RunSettings.parse(settings, parameters.getSourceLevel().get());
    }

    /**
     * The pairs of files to compare, each given as {@code before=after}.
     *
     * @param parameters the work's parameters
     *
     * @return the pairs
     */
    private static List<ChangeSelection.Pair> comparisons(Parameters parameters) {
        List<ChangeSelection.Pair> comparisons = new ArrayList<>();
        for (String pair : parameters.getComparisons().get()) {
            int divider = pair.indexOf('=');
            if (divider <= 0 || divider == pair.length() - 1) {
                throw new IllegalArgumentException("--compare takes before=after");
            }
            comparisons.add(new ChangeSelection.Pair(
                Path.of(pair.substring(0, divider)), Path.of(pair.substring(divider + 1))
            ));
        }
        return comparisons;
    }

    /**
     * Writes the run's counts and summary line as Java properties, which the task reads to report and to decide
     * whether to fail.
     *
     * @param target the summary's file
     * @param result the run's result
     *
     * @throws IOException when the file cannot be written
     */
    private static void writeSummary(RegularFileProperty target, Runner.Result result) throws IOException {
        Properties summary = new Properties();
        summary.setProperty("files", Integer.toString(result.files().size()));
        summary.setProperty("findings", Integer.toString(result.findings()));
        summary.setProperty("repairable", Integer.toString(result.repairable()));
        summary.setProperty("declined", Integer.toString(result.declined()));
        summary.setProperty("failed", Integer.toString(result.failed()));
        summary.setProperty("repaired", Integer.toString(result.changed()));
        summary.setProperty("line", Reports.summary(result));
        Path file = target.get().getAsFile().toPath();
        Files.createDirectories(file.getParent());
        try (var out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            summary.store(out, null);
        }
    }

    /**
     * Writes a report, creating its directory.
     *
     * @param target the report's file
     * @param text the report
     *
     * @throws IOException when it cannot be written
     */
    private static void write(RegularFileProperty target, String text) throws IOException {
        Path file = target.get().getAsFile().toPath();
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
