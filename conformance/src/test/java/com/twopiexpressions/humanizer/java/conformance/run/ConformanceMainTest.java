// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.conformance.TestPaths;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConformanceMainTest {

    @TempDir
    Path out;

    @Test
    void identityRunOverTheFeatureCorpusPasses() throws IOException {
        Path summary = assertRunPasses("identity", false);

        long files = featureFileCount();

        assertThat(Files.readString(summary))
        .contains("## Hard failures\n\nNone.")
        .contains("| java-features | " + files + " | 0 |");

        assertThat(Files.readAllLines(summary.resolveSibling("results.jsonl"))).hasSize((int) files);
    }

    @ParameterizedTest
    @ValueSource(strings = { "retab", "move-eol-comments", "block-eol-comments", "insert-braces" })
    void calibrationTransformsPassOverTheFeatureCorpus(String transform) throws IOException {
        Path summary = assertRunPasses(transform, true);

        assertThat(Files.readString(summary)).contains("## Hard failures\n\nNone.");
    }

    @Test
    void everyMutationOfTheFeatureCorpusIsDetected() throws IOException {
        Path summary = assertRunPasses("mutate", true);

        assertThat(Files.readString(summary)).contains(featureFileCount() + " files mutated.");
    }

    @Test
    void addsCheckersByName() throws IOException {
        int status = ConformanceMain.run(
            new String[] {
                "--repo",
                TestPaths.repoRoot().toString(),
                "--corpus",
                out.resolve("corpus").toString(),
                "--out",
                out.toString(),
                "--only",
                "java-features",
                "--checker",
                "service-test",
            },
            quiet()
        );

        assertThat(status).isZero();

        assertThat(Files.readString(out.resolve("reports/conformance/core-identity-java-features/results.jsonl")))
        .contains("\"service-test\":{\"input\":{\"status\":\"CHECKED\"");
    }

    @Test
    void rejectsUnknownOptions() {
        assertThatThrownBy(() -> ConformanceMain.run(new String[] { "--bogus" }, quiet()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Unknown option: --bogus");
    }

    @Test
    void reportsMissingValuesAndRequiredLocations() {
        assertThatThrownBy(() -> ConformanceMain.run(new String[] { "--checker" }, quiet()))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("--checker needs a value");

        assertThatThrownBy(() -> ConformanceMain.run(new String[] { "--repo", out.toString() }, quiet()))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("--repo, --corpus, and --out are required");

        assertThatThrownBy(() -> ConformanceMain.run(
            new String[] { "--repo", out.toString(), "--corpus", out.resolve("corpus").toString() }, quiet()
        )).isInstanceOf(IllegalArgumentException.class).hasMessage("--repo, --corpus, and --out are required");
    }

    @Test
    void returnsStatusOneForARunWithHardFailures() throws IOException {
        int status = ConformanceMain.run(arguments("service-breaking", "java-features"), quiet());

        assertThat(status).isOne();
        Path reports = out.resolve("service-breaking/reports/conformance/core-service-breaking-java-features");
        assertThat(Files.readString(reports.resolve("summary.md"))).contains("**I2**");
    }

    @Test
    void requiresTheRepositoryLocation() {
        assertThatThrownBy(() -> ConformanceMain.run(
            new String[] { "--corpus", out.resolve("corpus").toString(), "--out", out.toString() }, quiet()
        )).isInstanceOf(IllegalArgumentException.class).hasMessage("--repo, --corpus, and --out are required");
    }

    @Test
    void theSeparateCommandExitsWithTheRunsStatus() throws IOException, InterruptedException {
        Process passing = launch(arguments("identity", "java-features"));
        Process failing = launch(arguments("service-breaking", "java-features"));
        Process refused = launch(arguments("identity", "absent-corpus-entry"));

        assertThat(exit(passing)).startsWith("0:").contains("Report: ");
        assertThat(exit(failing)).startsWith("1:").contains("Report: ");
        assertThat(exit(refused)).startsWith("1:").contains("No corpus entries selected");
        assertThat(out.resolve("identity/reports/conformance/core-identity-absent-corpus-entry")).doesNotExist();
    }

    /**
     * The arguments of a run of one transform over one entry, without checkers.
     *
     * @param transform the transform's identifier
     * @param entry the corpus entry's identifier
     *
     * @return the arguments
     */
    private String[] arguments(String transform, String entry) {
        return new String[] {
            "--repo",
            TestPaths.repoRoot().toString(),
            "--corpus",
            out.resolve("corpus").toString(),
            "--out",
            out.resolve(transform).toString(),
            "--only",
            entry,
            "--transform",
            transform,
            "--no-checkers",
        };
    }

    /**
     * Starts the command in a JVM of its own with the test's class path.
     *
     * @param arguments the command line
     *
     * @return the process
     *
     * @throws IOException when the JVM cannot be started
     */
    private static Process launch(String[] arguments) throws IOException {
        List<String> command = new ArrayList<>(List.of(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp",
            System.getProperty("java.class.path"),
            ConformanceMain.class.getName()
        ));
        command.addAll(List.of(arguments));
        return new ProcessBuilder(command).redirectErrorStream(true).start();
    }

    /**
     * Waits for a process.
     *
     * @param process the process
     *
     * @return its exit status, a colon, and its output
     *
     * @throws IOException when the output cannot be read
     * @throws InterruptedException when the wait is interrupted
     */
    private static String exit(Process process) throws IOException, InterruptedException {
        try (var output = process.getInputStream()) {
            String text = new String(output.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            return process.waitFor() + ":" + text;
        } finally {
            process.destroy();
        }
    }

    @Test
    void refusesAnUnknownCorpusEntryBeforeWritingReports() {
        assertThatThrownBy(() -> ConformanceMain.run(
            new String[] {
                "--repo",
                TestPaths.repoRoot().toString(),
                "--corpus",
                out.resolve("corpus").toString(),
                "--out",
                out.toString(),
                "--only",
                "absent-corpus-entry",
            },
            quiet()
        )).isInstanceOf(IllegalArgumentException.class).hasMessage("No corpus entries selected");
        assertThat(out.resolve("reports")).doesNotExist();
    }

    /**
     * Runs one transform over the feature corpus, requires exit status 0, and returns the summary file.
     *
     * @param transform the transform's identifier
     * @param noCheckers whether the run skips the checkers
     *
     * @return the run's summary file
     *
     * @throws IOException when the run's files cannot be written or read
     */
    Path assertRunPasses(String transform, boolean noCheckers) throws IOException {
        List<String> args = new ArrayList<>(
            List.of(
                "--repo",
                TestPaths.repoRoot().toString(),
                "--corpus",
                out.resolve("corpus").toString(),
                "--out",
                out.toString(),
                "--tier",
                "core",
                "--only",
                "java-features",
                "--transform",
                transform
            )
        );

        if (noCheckers) {
            args.add("--no-checkers");
        }
        int status = ConformanceMain.run(args.toArray(String[]::new), quiet());
        Path summary = out.resolve("reports/conformance/core-" + transform + "-java-features/summary.md");
        assertThat(status).as(Files.readString(summary)).isZero();
        return summary;
    }

    static long featureFileCount() throws IOException {
        try (Stream<Path> walk = Files.walk(TestPaths.repoRoot().resolve("conformance/src/corpus/features"))) {
            return walk.filter(path -> path.toString().endsWith(".java")).count();
        }
    }

    private static PrintStream quiet() {
        return new PrintStream(OutputStream.nullOutputStream());
    }
}
