// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.Callable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/**
 * The {@code 2pih4j} command: checks and repairs Java files from a terminal, a script, or an agent.
 *
 * <p>Its exit status tells a script what happened without parsing the output: 0 when nothing is left to report, 1 when
 * findings are reported or left after repair, 2 when the command itself is wrong, such as an unknown option or setting,
 * and 3 when a file could not be read as Java or its repair failed. A higher status wins when several apply.
 *
 * <p>The command needs a JDK, not only a runtime, since it reads Java with javac, and javac reads source levels only up
 * to its own version: reading Java 25 needs JDK 25 or newer.
 */
@Command(
    name = "2pih4j",
    mixinStandardHelpOptions = true,
    versionProvider = Main.Version.class,
    description = "Checks and repairs the layout of Java source.",
    subcommands = {
        FileCommand.Check.class,
        FileCommand.Repair.class,
        FileCommand.Format.class,
        StatisticsCommand.class,
        InitCommand.class,
        SkillCommand.class,
        InfoCommands.Rules.class,
        InfoCommands.SettingsList.class,
        CommandLine.HelpCommand.class,
        InfoCommands.VersionCommand.class,
    },
    footer = {
        "",
        "Any setting can also be given as --<name>=<value>; '2pih4j settings' lists them.",
        "Exit status: 0 nothing to report, 1 findings, 2 wrong command, 3 a file not read or not repaired.",
    }
)
public final class Main implements Callable<Integer> {

    /**
     * Nothing left to report.
     */
    public static final int CLEAN = 0;

    /**
     * Findings were reported, or left after repair.
     */
    public static final int FINDINGS = 1;

    /**
     * The command was wrong: an unknown command, option, setting, or rule, or a path that does not exist.
     */
    public static final int USAGE = 2;

    /**
     * A file could not be read as Java, or its repair failed.
     */
    public static final int NOT_PROCESSED = 3;

    /**
     * Where reports go.
     */
    private final PrintStream out;

    /**
     * This command, to print its usage.
     */
    @Spec
    private CommandSpec spec;

    /**
     * Creates the root command.
     *
     * @param out where reports go
     */
    private Main(PrintStream out) {
        this.out = out;
    }

    /**
     * Runs the command and exits with its status.
     *
     * @param args the command line
     */
    public static void main(String[] args) {
        provideJavaHome(System.getProperties(), ProcessHandle.current().info().command());
        System.exit(run(args, System.out, System.err));
    }

    /**
     * Gives javac a Java home in a native executable, which has none.
     *
     * <p>javac's file manager resolves its platform locations from {@code java.home} when it starts, and fails when
     * the property is absent. Reading a file parses it without attribution, so javac never opens those locations,
     * and the directory holding the executable serves. On a JVM the property is always set and stays as it is.
     *
     * @param properties the system properties to complete
     * @param command the running executable's path, when the operating system reports it
     */
    static void provideJavaHome(Properties properties, Optional<String> command) {
        if (properties.getProperty("java.home") == null) {
            properties.setProperty(
                "java.home",
                command.map(path -> Path.of(path).toAbsolutePath().getParent()).map(Path::toString).orElse(".")
            );
        }
    }

    /**
     * Runs the command without exiting, for tests and for callers that embed the command.
     *
     * @param args the command line
     * @param out where the report goes
     * @param err where errors go
     *
     * @return the exit status
     */
    public static int run(String[] args, PrintStream out, PrintStream err) {
        return commandLine(out, err).execute(args);
    }

    /**
     * Shows the usage on the error stream when no command is given.
     *
     * @return {@link #USAGE}
     */
    @Override
    public Integer call() {
        spec.commandLine().usage(spec.commandLine().getErr());
        return USAGE;
    }

    /**
     * Returns where reports go.
     *
     * @return the report stream
     */
    PrintStream out() {
        return out;
    }

    /**
     * Builds the command line for one run. Usage errors print one line and a pointer to the command's help and give
     * {@link #USAGE}, as does a wrong setting, rule or path found while running; other failures propagate.
     *
     * @param out where reports and help go
     * @param err where errors go
     *
     * @return the command line
     */
    private static CommandLine commandLine(PrintStream out, PrintStream err) {
        CommandLine commandLine = new CommandLine(new Main(out));
        commandLine.setOut(new PrintWriter(out, true));
        commandLine.setErr(new PrintWriter(err, true));
        // A repeated option is no mistake: a later setting wins, and repeated rule selections accumulate.
        commandLine.setOverwrittenOptionsAllowed(true);
        for (CommandLine command : commandLine.getSubcommands().values()) {
            for (CommandSpec mixin : command.getCommandSpec().mixins().values()) {
                if (mixin.userObject() instanceof SettingsOptions settings) {
                    settings.addSettingOptions(command.getCommandSpec());
                }
            }
        }
        commandLine.setParameterExceptionHandler((failure, args) -> {
            CommandLine command = failure.getCommandLine();
            command.getErr().println("2pih4j: " + failure.getMessage());
            command.getErr().println("Run '" + command.getCommandSpec().qualifiedName() + " --help' for its usage.");
            return USAGE;
        });
        commandLine.setExecutionExceptionHandler((failure, command, parsed) -> {
            if (
                failure instanceof IllegalArgumentException || failure instanceof IOException
                || failure instanceof UncheckedIOException
            ) {
                command.getErr().println("2pih4j: " + failure.getMessage());
                return USAGE;
            }
            throw failure;
        });
        return commandLine;
    }

    /**
     * Writes a report to a file, creating its directory.
     *
     * @param path the file
     * @param report the report's text
     *
     * @throws IOException when the file cannot be written
     */
    static void writeReport(Path path, String report) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(path, report, StandardCharsets.UTF_8);
    }

    /**
     * Turns the files a change selection names into inputs, leaving out excluded ones.
     *
     * @param paths the selected files
     * @param directory the working directory
     * @param excludes glob patterns of files to skip
     *
     * @return the inputs
     *
     * @throws IOException when a selected file does not exist
     */
    static List<Runner.Input> implicitInputs(List<Path> paths, Path directory, List<String> excludes)
    throws IOException {
        List<PathMatcher> matchers = (
            excludes.stream().map(pattern -> directory.getFileSystem().getPathMatcher("glob:" + pattern))
            .toList()
        );
        List<Runner.Input> result = new ArrayList<>();
        for (Path path : paths) {
            if (!Files.isRegularFile(path)) {
                throw new IOException("No such source file: " + path);
            }
            Path root = path.startsWith(directory) ? directory : path.getParent();
            if (matchers.stream().noneMatch(matcher -> matcher.matches(root.relativize(path)))) {
                result.add(new Runner.Input(path, root));
            }
        }
        return result;
    }

    /**
     * Supplies the text of {@code --version}.
     */
    static final class Version implements CommandLine.IVersionProvider {

        /**
         * Creates the provider; picocli instantiates it.
         */
        Version() {
            // Instantiated by picocli.
        }

        /**
         * Returns the version line.
         *
         * @return one line naming the command and its version
         */
        @Override
        public String[] getVersion() {
            return new String[] { Information.versionLine() };
        }
    }
}
