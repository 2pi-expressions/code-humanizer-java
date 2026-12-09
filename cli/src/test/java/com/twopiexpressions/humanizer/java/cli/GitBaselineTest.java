// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Reads Git baselines from real worktrees whose metadata Git cannot resolve, and stops a command whose wait is
 * interrupted.
 */
class GitBaselineTest {

    @TempDir
    Path directory;

    @Test
    void refusesAHeadThatGitCannotResolveAndLeavesTheWorktreeAlone() throws Exception {
        initializeGit();
        Path source = Files.writeString(directory.resolve("T.java"), "class T {\n    int value=1;\n}\n");
        git("add", "--", "T.java");
        git(
            "-c",
            "user.name=Humanizer Test",
            "-c",
            "user.email=humanizer@example.invalid",
            "-c",
            "commit.gpgsign=false",
            "-c",
            "core.hooksPath=" + directory.resolve("no-hooks"),
            "commit",
            "--quiet",
            "-m",
            "baseline"
        );
        git("pack-refs", "--all");
        Path packed = directory.resolve(".git/packed-refs");
        Files.writeString(packed, Files.readString(packed) + "not a packed reference\n");
        String index = git("ls-files", "--stage");

        assertThat(new GitBaseline(directory, "index").contains(source)).isTrue();

        assertThatThrownBy(() -> new GitBaseline(directory, "head"))
        .isInstanceOf(IOException.class).hasMessage("Cannot resolve Git HEAD in " + directory);

        assertThat(Files.readString(source)).isEqualTo("class T {\n    int value=1;\n}\n");
        assertThat(git("ls-files", "--stage")).isEqualTo(index);
    }

    @Test
    void anInterruptedWaitStopsTheCommandAndKeepsTheInterrupt() throws Exception {
        Path program = Files.writeString(directory.resolve("ClosedOutput.java"), """
            class ClosedOutput {
                public static void main(String[] arguments) throws InterruptedException {
                    System.out.close();
                    Thread.sleep(120_000);
                }
            }
            """);
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        Process process = (
            new ProcessBuilder(java.toString(), program.toString()).redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        );
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> GitBaseline.collect(process, directory))
            .isInstanceOf(IOException.class)
            .hasMessage("Interrupted while reading Git metadata in " + directory)
            .hasCauseInstanceOf(InterruptedException.class);

            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
        assertThat(process.waitFor(60, TimeUnit.SECONDS)).isTrue();
    }

    private void initializeGit() throws IOException, InterruptedException {
        try {
            git("--version");
        } catch (IOException unavailable) {
            Assumptions.abort("Git is unavailable: " + unavailable.getMessage());
        }
        git("init", "--quiet");
    }

    private String git(String... arguments) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("git", "-C", directory.toString()));
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        try (var output = process.getInputStream()) {
            String text = new String(output.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(process.waitFor()).as(text).isZero();
            return text;
        } finally {
            process.destroy();
        }
    }
}
