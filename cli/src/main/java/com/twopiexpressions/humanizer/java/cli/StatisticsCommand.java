// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.CodeStatistics;
import java.io.IOException;
import java.nio.file.Path;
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
 * {@code 2pih4j statistics}: reports line lengths and the maximum line length that {@code auto} would choose.
 */
@Command(
    name = "statistics",
    mixinStandardHelpOptions = true,
    versionProvider = Main.Version.class,
    description = "Report line lengths and the maximum line length 'auto' would choose."
)
final class StatisticsCommand implements Callable<Integer> {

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
     * The report format.
     */
    @Option(
        names = "--format",
        paramLabel = "text|markdown",
        description = "Statistics default to text. Choose Markdown for rendering or sharing."
    )
    private String format = "text";

    /**
     * The file to write the report to, if any.
     */
    @Option(names = "--report", paramLabel = "<file>", description = "Write the report to a file.")
    private Path report;

    /**
     * Creates the command; picocli fills it.
     */
    StatisticsCommand() {
        // Filled by picocli.
    }

    /**
     * Prints the code statistics of the files, or writes them to a file.
     *
     * @return the exit status
     *
     * @throws IOException when a file cannot be read or written
     */
    @Override
    public Integer call() throws IOException {
        if (!format.equals("text") && !format.equals("markdown")) {
            throw new CommandLine.ParameterException(
                spec.commandLine(), "--format takes text or markdown, not '" + format + "'"
            );
        }
        if (inputOptions.paths().isEmpty()) {
            throw new IllegalArgumentException("No files or directories given");
        }
        RunSettings settings = settingsOptions.settings();
        List<Runner.Input> inputs = Runner.collect(inputOptions.paths(), inputOptions.excludes());
        if (report != null) {
            Runner.requireReportApart(report, inputs, null, null, settingsOptions.settingsFile());
        }
        Runner.Statistics measured = Runner.statistics(inputs, settings);
        CodeStatistics.Format chosen = (
            format.equals("markdown") ? CodeStatistics.Format.MARKDOWN : CodeStatistics.Format.TEXT
        );
        String text = measured.report("Line lengths", chosen);
        if (report == null) {
            main.out().print(text);
        } else {
            Main.writeReport(report, text);
            main.out().println("2pih4j statistics: " + report);
        }
        return measured.declined() > 0 ? Main.NOT_PROCESSED : Main.CLEAN;
    }
}
