// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.ParentCommand;

/**
 * The commands that print what the Humanizer knows and take no arguments: {@code rules}, {@code settings} and
 * {@code version}.
 */
final class InfoCommands {

    /**
     * Not instantiable: it only groups the commands.
     */
    private InfoCommands() {
        // Groups the commands only.
    }

    /**
     * {@code 2pih4j rules}.
     */
    @Command(
        name = "rules",
        mixinStandardHelpOptions = true,
        versionProvider = Main.Version.class,
        description = "List the rules, each with why it exists and how to satisfy it."
    )
    static final class Rules implements Callable<Integer> {

        /**
         * The root command, which holds the output streams.
         */
        @ParentCommand
        private Main main;

        /**
         * Creates the command; picocli fills it.
         */
        Rules() {
            // Filled by picocli.
        }

        /**
         * Prints each rule with why it exists and how to satisfy it.
         *
         * @return the exit status
         */
        @Override
        public Integer call() {
            Information.printRules(main.out());
            return Main.CLEAN;
        }
    }

    /**
     * {@code 2pih4j settings}.
     */
    @Command(
        name = "settings",
        mixinStandardHelpOptions = true,
        versionProvider = Main.Version.class,
        description = "List the settings and the values each takes."
    )
    static final class SettingsList implements Callable<Integer> {

        /**
         * The root command, which holds the output streams.
         */
        @ParentCommand
        private Main main;

        /**
         * Creates the command; picocli fills it.
         */
        SettingsList() {
            // Filled by picocli.
        }

        /**
         * Prints each setting with the values it takes.
         *
         * @return the exit status
         */
        @Override
        public Integer call() {
            Information.printSettings(main.out());
            return Main.CLEAN;
        }
    }

    /**
     * {@code 2pih4j version}.
     */
    @Command(
        name = "version",
        mixinStandardHelpOptions = true,
        versionProvider = Main.Version.class,
        description = "Show the version."
    )
    static final class VersionCommand implements Callable<Integer> {

        /**
         * The root command, which holds the output streams.
         */
        @ParentCommand
        private Main main;

        /**
         * Creates the command; picocli fills it.
         */
        VersionCommand() {
            // Filled by picocli.
        }

        /**
         * Prints the command's name and version.
         *
         * @return the exit status
         */
        @Override
        public Integer call() {
            main.out().println(Information.versionLine());
            return Main.CLEAN;
        }
    }
}
