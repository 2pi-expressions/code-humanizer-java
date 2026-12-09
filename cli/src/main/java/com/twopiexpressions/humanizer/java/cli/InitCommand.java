// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;

/**
 * {@code 2pih4j init}: writes the settings template, unless a settings file exists.
 */
@Command(
    name = "init",
    mixinStandardHelpOptions = true,
    versionProvider = Main.Version.class,
    description = "Write config/humanizer.yml, every setting commented out with its default, unless one exists."
)
final class InitCommand implements Callable<Integer> {

    /**
     * The root command, which holds the output streams.
     */
    @ParentCommand
    private Main main;

    /**
     * The file to write instead of the default, if any.
     */
    @Option(names = "--out", paramLabel = "<file>", description = "Write the settings file there instead.")
    private Path out;

    /**
     * Creates the command; picocli fills it.
     */
    InitCommand() {
        // Filled by picocli.
    }

    /**
     * Writes the settings template in the current directory, or where {@code --out} says, unless the file exists.
     *
     * @return the exit status
     *
     * @throws IOException when the file cannot be written
     */
    @Override
    public Integer call() throws IOException {
        if (out == null && ConfigFile.find(Path.of(".")) != null) {
            main.out().println("2pih4j init: using the existing settings file");
            return Main.CLEAN;
        }
        Path file = out != null ? out : Path.of(ConfigFile.DEFAULT_PATH);
        boolean created = ConfigFile.initialize(file);
        main.out().println("2pih4j init: " + (created ? "wrote " : "using ") + file);
        return Main.CLEAN;
    }
}
