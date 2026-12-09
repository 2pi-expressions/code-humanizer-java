// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Spec;

/**
 * A command that checks or repairs Java files: {@code check}, {@code repair} or {@code format}.
 */
abstract class FileCommand implements Callable<Integer> {

    /**
     * The root command, which holds the output streams.
     */
    @ParentCommand
    private Main main;

    /**
     * This command, for usage errors.
     */
    @Spec
    private CommandSpec spec;

    /**
     * The settings.
     */
    @Mixin
    private SettingsOptions settingsOptions;

    /**
     * The files to read.
     */
    @Mixin
    private InputOptions inputOptions;

    /**
     * Selected line ranges, each as {@code file:ranges}.
     */
    @Option(
        names = "--lines",
        paramLabel = "<file>:<ranges>",
        description = "Select one-based ranges such as src/Foo.java:8-12,19; repeatable."
    )
    private List<String> lines = new ArrayList<>();

    /**
     * Files to compare, in pairs of a baseline and its working file.
     */
    @Option(
        names = "--compare",
        arity = "2",
        paramLabel = "<file>",
        description = "Compare a before and an after file and process the after file; repeatable."
    )
    private List<Path> compare = new ArrayList<>();

    /**
     * The report format.
     */
    @Option(
        names = "--format",
        paramLabel = "text|json",
        description = "Diagnostics default to text. JSON has one object per line."
    )
    private String format = "text";

    /**
     * The file to write the report to, if any.
     */
    @Option(
        names = "--report",
        paramLabel = "<file>",
        description = (
            "Write the report to a file; print only the summary."
        )
    )
    private Path report;

    /**
     * Whether explanations are left out.
     */
    @Option(names = "--brief", description = "Leave out each finding's explanation.")
    private boolean brief;

    /**
     * Creates the command; picocli fills it.
     */
    FileCommand() {
        // Filled by picocli.
    }

    /**
     * Returns what the command does to the files.
     *
     * @return check, repair or format
     */
    abstract Runner.Mode mode();

    /**
     * Returns the directory to write repaired files to instead of in place.
     *
     * @return the directory, or {@code null} to repair in place or for {@code check}
     */
    Path out() {
        return null;
    }

    /**
     * Runs the command and prints the report, or writes it to a file and prints the summary.
     *
     * @return the exit status
     *
     * @throws IOException when a file cannot be read or written
     */
    @Override
    public Integer call() throws IOException {
        if (!format.equals("text") && !format.equals("json")) {
            throw new CommandLine.ParameterException(
                spec.commandLine(), "--format takes text or json, not '" + format + "'"
            );
        }
        // Picocli takes --compare's values two at a time, so they always pair up.
        List<ChangeSelection.Pair> comparisons = new ArrayList<>();
        for (int index = 0; index < compare.size(); index += 2) {
            comparisons.add(new ChangeSelection.Pair(compare.get(index), compare.get(index + 1)));
        }
        RunSettings settings = settingsOptions.settings();
        Path directory = Path.of("").toAbsolutePath().normalize();
        ChangeSelection selection = new ChangeSelection(settings.changes(), directory, lines, comparisons);
        List<Path> paths = inputOptions.paths();
        if (selection.treeComparison() && (paths.size() != 1 || !Files.isDirectory(paths.get(0)))) {
            throw new IllegalArgumentException("--before-tree requires one after directory");
        }
        if (paths.isEmpty() && !selection.partial()) {
            throw new IllegalArgumentException("No files or directories given");
        }
        List<Runner.Input> inputs = (
            paths.isEmpty()
            ? Main.implicitInputs(selection.defaultPaths(directory), directory, inputOptions.excludes())
            : Runner.collect(paths, inputOptions.excludes())
        );
        Runner.Request request = new Runner.Request(
            mode(),
            inputs,
            settings.formatting(),
            settings.sourceLevel(),
            settings.encoding(),
            settings.rules(),
            settings.skipRules(),
            out(),
            selection
        );
        if (report != null) {
            Runner.requireReportApart(report, inputs, out(), selection, settingsOptions.settingsFile());
        }
        Runner.Result result = Runner.run(request);
        String text = format.equals("json") ? Reports.json(result) : Reports.text(result, brief, "run 2pih4j repair");
        PrintStream output = main.out();
        if (report != null) {
            Main.writeReport(report, text);
            output.println(Reports.summary(result));
        } else {
            output.print(text);
        }
        if (result.declined() > 0 || result.failed() > 0) {
            return Main.NOT_PROCESSED;
        }
        return result.findings() > 0 ? Main.FINDINGS : Main.CLEAN;
    }

    /**
     * {@code 2pih4j check}.
     */
    @Command(
        name = "check",
        mixinStandardHelpOptions = true,
        versionProvider = Main.Version.class,
        description = "Report what does not follow the rules; change nothing."
    )
    static final class Check extends FileCommand {

        /**
         * Creates the command; picocli fills it.
         */
        Check() {
            // Filled by picocli.
        }

        @Override
        Runner.Mode mode() {
            return Runner.Mode.CHECK;
        }
    }

    /**
     * {@code 2pih4j repair}.
     */
    @Command(
        name = "repair",
        mixinStandardHelpOptions = true,
        versionProvider = Main.Version.class,
        description = "Repair what can be repaired, in place or under --out, and report what is left."
    )
    static final class Repair extends FileCommand {

        /**
         * The directory to write repaired files to, if any.
         */
        @Option(
            names = "--out",
            paramLabel = "<directory>",

            description = "Write every file there, under its path relative to the directory given, instead of in"
            + " place; the inputs are never changed."
        )
        private Path out;

        /**
         * Creates the command; picocli fills it.
         */
        Repair() {
            // Filled by picocli.
        }

        @Override
        Runner.Mode mode() {
            return Runner.Mode.REPAIR;
        }

        @Override
        Path out() {
            return out;
        }
    }

    /**
     * {@code 2pih4j format}.
     */
    @Command(
        name = "format",
        mixinStandardHelpOptions = true,
        versionProvider = Main.Version.class,
        description = "Repair, normalize operator spacing, and reflow eligible strings, in place or under --out."
    )
    static final class Format extends FileCommand {

        /**
         * The directory to write formatted files to, if any.
         */
        @Option(
            names = "--out",
            paramLabel = "<directory>",

            description = "Write every file there, under its path relative to the directory given, instead of in"
            + " place; the inputs are never changed."
        )
        private Path out;

        /**
         * Creates the command; picocli fills it.
         */
        Format() {
            // Filled by picocli.
        }

        @Override
        Runner.Mode mode() {
            return Runner.Mode.FORMAT;
        }

        @Override
        Path out() {
            return out;
        }
    }
}
