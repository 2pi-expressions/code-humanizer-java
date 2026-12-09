// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;

/**
 * Repairs the edge-case samples under {@code samples/input} and compares the results with {@code samples/expected}.
 *
 * <p>Each directory under {@code samples/input} is a topic, repaired as one run with the settings of its own
 * {@code humanizer.properties}, if it has one. The repaired files and the topic's report are written under
 * {@code cli/build/samples/<topic>}, mirroring the input paths, so the samples themselves are never changed. A sample
 * need not compile, or even parse: one that javac cannot read is expected to come back unchanged and be reported as
 * not read.
 *
 * <p>With the system property {@code humanizer.updateSamples} set to {@code true}, which the Gradle task
 * {@code updateSamples} sets, the results replace the expected files instead of being compared with them, after an
 * intended change of behavior; the change then shows in the diff of {@code samples/expected}.
 */
class SamplesTest {

    private static final Path REPOSITORY = Path.of(
        System.getProperty("humanizer.repoRoot", "..")
    ).toAbsolutePath().normalize();

    private static final Path INPUT = REPOSITORY.resolve("samples/input");
    private static final Path EXPECTED = REPOSITORY.resolve("samples/expected");
    private static final Path OUTPUT = REPOSITORY.resolve("cli/build/samples");
    private static final boolean UPDATE = Boolean.getBoolean("humanizer.updateSamples");

    @TestFactory
    Stream<DynamicTest> eachTopicRepairsAsExpected() throws IOException {
        List<DynamicTest> tests = new ArrayList<>();
        try (Stream<Path> topics = Files.list(INPUT)) {
            for (Path topic : topics.filter(Files::isDirectory).sorted().toList()) {
                tests.add(DynamicTest.dynamicTest(topic.getFileName().toString(), () -> check(topic)));
            }
        }
        return tests.stream();
    }

    @TestFactory
    @Tag("partial-detection")
    Stream<DynamicTest> parserFixturesReadAndRepair() {
        return Stream.of("conformance/src/corpus/features", "syntax/src/test/fixtures/quirks").map(
            name ->
            DynamicTest.dynamicTest(
                name,
                () -> {
                    List<Runner.Input> inputs = Runner.collect(List.of(REPOSITORY.resolve(name)), List.of());
                    Path output = OUTPUT.resolve(Path.of(name).getFileName());
                    delete(output);
                    RunSettings settings = RunSettings.parse(Map.of("max-line-length", "80"), 0);
                    Runner.Result repaired = repair(inputs, settings, output, null);
                    assertThat(repaired.files()).isNotEmpty();
                    assertThat(repaired.files()).allSatisfy(result -> {
                        assertThat(result.declined()).as(result.input().display()).isNull();
                        assertThat(result.failure()).as(result.input().display()).isNull();
                    });
                    assertStable(output, settings, null);
                }
            )
        );
    }

    private static void assertStable(Path output, RunSettings settings, ChangeSelection selection) throws IOException {
        List<Runner.Input> repaired = Runner.collect(List.of(output), List.of());
        Runner.Result second = repair(repaired, settings, null, selection);
        assertThat(second.files()).allSatisfy(result -> {
            assertThat(result.changed()).as(result.input().display()).isFalse();
            assertThat(result.failure()).as(result.input().display()).isNull();
        });
    }

    private static Runner.Result repair(
        List<Runner.Input> inputs, RunSettings settings, Path output, ChangeSelection selection
    ) throws IOException {
        return Runner.run(new Runner.Request(
            Runner.Mode.REPAIR,
            inputs,
            settings.formatting(),
            settings.sourceLevel(),
            settings.encoding(),
            settings.rules(),
            settings.skipRules(),
            output,
            selection
        ));
    }

    private static void check(Path topic) throws IOException {
        String name = topic.getFileName().toString();
        Path output = OUTPUT.resolve(name);
        delete(output);
        Path config = topic.resolve("humanizer.properties");
        RunSettings settings = RunSettings.parse(Files.exists(config) ? ConfigFile.read(config) : Map.of(), 0);
        ChangeSelection selection = new ChangeSelection(settings.changes(), topic, List.of(), List.of());
        Runner.Result result = repair(inputs(topic), settings, output, selection);
        assertStable(output, settings, selection);
        Files.writeString(
            output.resolve("report.txt"), Reports.text(result, true, "run 2pih4j repair"), StandardCharsets.UTF_8
        );
        if (UPDATE) {
            delete(EXPECTED.resolve(name));
            copy(output, EXPECTED.resolve(name));
            return;
        }
        List<Path> produced = files(output);
        assertThat(produced).as("the files of topic %s", name).isEqualTo(files(EXPECTED.resolve(name)));
        for (Path relative : produced) {
            assertThat(Files.readAllBytes(output.resolve(relative)))
            .as("%s/%s; run ./gradlew :cli:updateSamples to accept an intended change", name, relative)
            .isEqualTo(Files.readAllBytes(EXPECTED.resolve(name).resolve(relative)));
        }
    }

    private static List<Runner.Input> inputs(Path topic) throws IOException {
        Path sources = topic.resolve("source-files.txt");
        if (!Files.exists(sources)) {
            return (
                Runner.collect(List.of(topic), List.of()).stream()
                .map(input -> new Runner.Input(input.file(), topic)).toList()
            );
        }
        List<Runner.Input> result = new ArrayList<>();
        for (String line : Files.readAllLines(sources)) {
            String name = line.strip();
            if (name.isEmpty() || name.startsWith("#")) {
                continue;
            }
            Path file = INPUT.resolve(name).normalize();
            if (!file.startsWith(INPUT) || !name.endsWith(".java") || !Files.isRegularFile(file)) {
                throw new IOException("Expected a Java fixture below " + INPUT + ": " + name);
            }
            result.add(new Runner.Input(file, file.getParent()));
        }
        return result;
    }

    private static List<Path> files(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(directory)) {
            return walk.filter(Files::isRegularFile).map(directory::relativize).sorted().toList();
        }
    }

    private static void copy(Path from, Path to) throws IOException {
        for (Path relative : files(from)) {
            Path target = to.resolve(relative);
            Files.createDirectories(target.getParent());
            Files.copy(from.resolve(relative), target);
        }
    }

    private static void delete(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(directory)) {
            for (Path path : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
