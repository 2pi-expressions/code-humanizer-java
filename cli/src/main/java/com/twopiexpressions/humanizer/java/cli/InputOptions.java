// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/**
 * The files and directories a command reads, and the files it skips.
 */
final class InputOptions {

    /**
     * Glob patterns of files to skip.
     */
    @Option(
        names = "--exclude",
        paramLabel = "<glob>",
        description = "Skip files whose path below a given directory matches; repeatable."
    )
    private List<String> excludes = new ArrayList<>();

    /**
     * The files and directories to read.
     */
    @Parameters(paramLabel = "<path>", arity = "0..*", description = "Java files, or directories to search for them.")
    private List<Path> paths = new ArrayList<>();

    /**
     * Creates the group; picocli fills it.
     */
    InputOptions() {
        // Filled by picocli.
    }

    /**
     * Returns the patterns of files to skip.
     *
     * @return the glob patterns
     */
    List<String> excludes() {
        return excludes;
    }

    /**
     * Returns the files and directories to read.
     *
     * @return the paths, in the order given
     */
    List<Path> paths() {
        return paths;
    }
}
