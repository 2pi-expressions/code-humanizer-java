// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import com.twopiexpressions.humanizer.java.cli.ConfigFile;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import javax.inject.Inject;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileTree;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Nested;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.SourceTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.jvm.toolchain.JavaLauncher;
import org.gradle.work.DisableCachingByDefault;
import org.gradle.workers.WorkerExecutor;

/**
 * What {@link HumanizerCheck} and {@link HumanizerRepair} share: their sources, settings, and reports, and running the
 * engine in a worker process on the configured JDK. The plugin configures both from the {@code humanizer} extension.
 */
@DisableCachingByDefault(because = "Each concrete task decides; a repair rewrites its inputs")
public abstract class HumanizerTask extends SourceTask {

    /**
     * The most report lines a task prints; the report files hold all of them.
     */
    private static final int PRINTED_LINES = 400;

    @Internal
    @Override
    public FileTree getSource() {
        return super.getSource();
    }

    /**
     * The selected inputs. An empty selection still produces a report.
     */
    @InputFiles
    @PathSensitive(PathSensitivity.ABSOLUTE)
    public FileTree getSelectedSources() {
        return getSource();
    }

    /**
     * The settings file, if any.
     *
     * @return the file
     */
    @Optional
    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getConfigFile();

    /**
     * The settings that win over the file.
     *
     * @return the settings
     */
    @Input
    public abstract MapProperty<String, String> getSettings();

    /**
     * The source level the sources are read at.
     *
     * @return the level
     */
    @Optional
    @Input
    public abstract Property<Integer> getSourceLevel();

    /**
     * The project's Java source level when no 2pi Code Humanizer setting overrides it.
     */
    @Input
    public abstract Property<Integer> getInferredSourceLevel();

    /**
     * The extension settings, applied before settings on this task.
     */
    @Input
    public abstract MapProperty<String, String> getProjectSettings();

    /**
     * Overrides the source-file charset.
     */
    @Optional
    @Input
    public abstract Property<String> getEncoding();

    /**
     * Overrides one setting for this task.
     *
     * @param name the contract's name of the setting
     * @param value its value; numbers and words are both written as they read
     */
    public void setting(String name, Object value) {
        getSettings().put(name, String.valueOf(value));
    }

    /**
     * Selects a Git baseline for this invocation.
     *
     * @param value {@code all}, {@code head} or {@code index}
     */
    @Option(option = "changed", description = "Select entire files or compare with Git HEAD or the index.")
    public void changedOption(String value) {
        setting("changed", value);
    }

    /**
     * Selects a source-tree baseline relative to the Java project.
     *
     * @param value the baseline directory
     */
    @Option(option = "before-tree", description = "Compare with the same relative files in this directory.")
    public void beforeTreeOption(String value) {
        setting("before-tree", value);
        setting("changed", "tree");
    }

    /**
     * Selects the spillover policy.
     *
     * @param value {@code strict} or {@code minimal}
     */
    @Option(option = "spillover", description = "Choose strict or minimal spillover.")
    public void spilloverOption(String value) {
        setting("spillover", value);
    }

    /**
     * Selects the operations that permit full-file promotion.
     *
     * @param value {@code both}, {@code repair}, {@code format} or {@code never}
     */
    @Option(option = "full-on", description = "Allow full-file promotion for both, repair, format, or never.")
    public void fullOnOption(String value) {
        setting("full-on", value);
    }

    /**
     * Explicit lines relative to the Java project.
     */
    @Optional
    @Input
    @Option(option = "lines", description = "Select file:ranges, for example src/main/java/Foo.java:4-7,9.")
    public abstract ListProperty<String> getLineRanges();

    /**
     * Explicit baseline and after paths relative to the Java project.
     */
    @Optional
    @Input
    @Option(option = "compare", description = "Compare before=after for an after file in the selected sources.")
    public abstract ListProperty<String> getComparisons();

    /**
     * The only rules to run, or none for all.
     *
     * @return the rules
     */
    @Optional
    @Input
    public abstract ListProperty<String> getRules();

    /**
     * The rules not to run.
     *
     * @return the rules
     */
    @Optional
    @Input
    public abstract ListProperty<String> getSkipRules();

    /**
     * The JDK that runs the engine.
     *
     * @return the launcher
     */
    @Nested
    public abstract Property<JavaLauncher> getJavaLauncher();

    /**
     * The build root reports show paths relative to.
     *
     * @return the directory
     */
    @Internal
    public abstract DirectoryProperty getRootDirectory();

    /**
     * The qualified repair task path displayed in diagnostics.
     */
    @Input
    public abstract Property<String> getRepairTaskPath();

    /**
     * Format of diagnostics printed to the console.
     */
    @Input
    public abstract Property<String> getReportFormat();

    /**
     * Selects text or JSON Lines for console diagnostics.
     *
     * @param format {@code text} or {@code json}
     */
    @Option(option = "format", description = "Console diagnostics format (text or json).")
    public void reportFormatOption(String format) {
        getReportFormat().set(format);
    }

    /**
     * Whether the text report omits explanatory notes.
     */
    @Input
    public abstract Property<Boolean> getBrief();

    /**
     * Controls explanations in the text report.
     *
     * @param brief whether explanations are left out
     */
    @Option(option = "brief", description = "Omit explanations from text diagnostics.")
    public void briefOption(boolean brief) {
        getBrief().set(brief);
    }

    /**
     * Selects a directory for both report formats.
     *
     * @param path the report directory, relative to the Java project
     */
    @Option(option = "report-directory", description = "Directory for the text and JSON Lines reports.")
    public void reportDirectoryOption(String path) {
        getReportDirectory().set(getProjectLocation().get().dir(path));
    }

    @Internal
    public abstract DirectoryProperty getProjectLocation();

    protected void configureRepairOutput(HumanizerWork.Parameters parameters) {
    }

    /**
     * The directory the reports go to.
     *
     * @return the directory
     */
    @Internal
    public abstract DirectoryProperty getReportDirectory();

    /**
     * Runs work in worker processes.
     *
     * @return the executor
     */
    @Inject
    protected abstract WorkerExecutor getWorkerExecutor();

    /**
     * Whether this task checks or repairs.
     *
     * @return the mode's name
     */
    protected abstract String mode();

    /**
     * What to do once the engine has run: report, and fail or not.
     *
     * @param summary the run's summary, as the worker wrote it
     * @param report the text report
     */
    protected abstract void finish(Properties summary, File report);

    /**
     * Runs the engine over the sources in a worker process, then finishes.
     */
    @TaskAction
    public void run() {
        String format = getReportFormat().get();
        if (!format.equals("text") && !format.equals("json")) {
            throw new GradleException("2pi Code Humanizer report format must be text or json");
        }
        File reports = getReportDirectory().get().getAsFile();
        String name = mode().toLowerCase(java.util.Locale.ROOT);
        File text = new File(reports, name + ".txt");
        File json = new File(reports, name + ".json");
        File summaryFile = new File(reports, name + "-summary.properties");
        var queue = workerQueue(getWorkerExecutor(), getJavaLauncher().get());
        queue.submit(
            HumanizerWork.class,
            parameters -> {
                parameters.getMode().set(mode());
                parameters.getFiles().from(getSelectedSources().getFiles());
                parameters.getRoot().set(getRootDirectory());
                parameters.getProjectDirectory().set(getProjectLocation());
                parameters.getConfigFile().set(getConfigFile());
                parameters.getSettings().set(overrides());
                parameters.getSourceLevel().set(getInferredSourceLevel());
                parameters.getRepairTaskPath().set(getRepairTaskPath());
                parameters.getBrief().set(getBrief());
                parameters.getLineRanges().set(getLineRanges().getOrElse(List.of()));
                parameters.getComparisons().set(getComparisons().getOrElse(List.of()));
                configureRepairOutput(parameters);
                parameters.getTextReport().set(text);
                parameters.getJsonReport().set(json);
                parameters.getSummary().set(summaryFile);
            }
        );
        queue.await();
        Properties summary = new Properties();
        try (Reader in = Files.newBufferedReader(summaryFile.toPath(), StandardCharsets.UTF_8)) {
            summary.load(in);
        } catch (IOException e) {
            // Defensive path: The worker writes the summary after its reports or fails the task itself. A summary
            // removed or made unreadable before this read fails the task as an I/O error.
            throw new UncheckedIOException(e);
        }
        finish(summary, format.equals("json") ? json : text);
    }

    /**
     * Git and external baseline files vary independently of Gradle's declared source inputs.
     */
    boolean usesExternalBaseline() {
        if (!getComparisons().getOrElse(List.of()).isEmpty()) {
            return true;
        }
        Map<String, String> settings = new LinkedHashMap<>();
        if (getConfigFile().isPresent()) {
            try {
                settings.putAll(ConfigFile.read(getConfigFile().get().getAsFile().toPath()));
            } catch (IOException e) {
                // Defensive path: Gradle fingerprints this input file before it evaluates up-to-date and caching
                // specs, so an unreadable file fails the task there. A file made unreadable in between fails here.
                throw new UncheckedIOException(e);
            }
        }
        settings.putAll(overrides());
        return (
            settings.containsKey("before-tree") || !settings.getOrDefault("changed", "all").strip()
            .equalsIgnoreCase("all")
        );
    }

    Map<String, String> overrides() {
        Map<String, String> settings = new LinkedHashMap<>(getProjectSettings().get());
        settings.putAll(getSettings().get());
        TwoPiHumanizerExtension.putTypedSettings(
            settings,
            getSourceLevel().getOrNull(),
            getEncoding().getOrNull(),
            getRules().getOrNull(),
            getSkipRules().getOrNull()
        );
        return settings;
    }

    static org.gradle.workers.WorkQueue workerQueue(WorkerExecutor executor, JavaLauncher launcher) {
        return executor.processIsolation(spec -> {
            spec.getClasspath().from(engineClasspath());
            spec.forkOptions(options -> {
                options.setExecutable(launcher.getExecutablePath().getAsFile().getAbsolutePath());
                options.setMaxHeapSize("2g");
            });
        });
    }

    /**
     * Prints a report to the build's output, up to a bound, so that a person or an agent sees the findings with their
     * explanations without opening the file.
     *
     * @param report the text report
     */
    protected void print(File report) {
        try {
            var lines = Files.readAllLines(report.toPath(), StandardCharsets.UTF_8);
            lines.stream().limit(PRINTED_LINES).forEach(line -> getLogger().lifecycle(line));
            if (lines.size() > PRINTED_LINES) {
                getLogger().lifecycle("... " + (lines.size() - PRINTED_LINES) + " more lines in " + report);
            }
        } catch (IOException e) {
            // Defensive path: The worker has written this report before the task prints it. A report removed or made
            // unreadable in between fails the task as an I/O error.
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The count of a summary entry.
     *
     * @param summary the summary
     * @param name the entry's name
     *
     * @return its count
     */
    protected static int count(Properties summary, String name) {
        return Integer.parseInt(summary.getProperty(name, "0"));
    }

    /**
     * The classes the worker needs: the plugin's, the command line's runner, the engine, and the source model, wherever
     * this build loaded them from: jars from a repository, or the outputs of an included build.
     */
    private static Set<File> engineClasspath() {
        Set<File> files = new LinkedHashSet<>();
        for (Class<?> type : new Class<?>[] {
            HumanizerWork.class,
            com.twopiexpressions.humanizer.java.cli.Runner.class,
            com.twopiexpressions.humanizer.java.engine.Engine.class,
            com.twopiexpressions.humanizer.java.syntax.Syntax.class,
        }) {
            try {
                files.add(new File(type.getProtectionDomain().getCodeSource().getLocation().toURI()));
            } catch (URISyntaxException e) {
                // Defensive path: Gradle loads these classes from file URLs that it builds from valid paths. A class
                // loader reporting a malformed location stops the task before a worker starts.
                throw new GradleException("Cannot locate the classes of " + type.getName(), e);
            }
        }
        return files;
    }
}
