// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs the worker action in the test JVM with the parameters a task would pass, to check how it names its inputs,
 * which settings it reads, and which parameters and destinations it refuses.
 */
class HumanizerWorkTest {

    private static final String UNREPAIRED = "class Outside {\n  int a;\n}\n";

    @TempDir
    Path build;

    @TempDir
    Path outside;

    @Test
    void namesASourceOutsideTheBuildRootByItsAbsolutePathAndUsesTheDefaults() throws IOException {
        Path source = Files.writeString(outside.resolve("Outside.java"), UNREPAIRED);
        HumanizerWork.Parameters parameters = parameters();
        parameters.getFiles().from(source.toFile());

        work(parameters).execute();

        String report = Files.readString(build.resolve("reports/check.txt"));
        assertThat(report).startsWith(source.toAbsolutePath() + ":2: warning: [block-indentation]").contains(
            "2pih4j check: 1 file, maximum line length 120, 1 finding (1 repairable)."
        );
        Properties summary = new Properties();
        try (var in = Files.newBufferedReader(build.resolve("reports/check-summary.properties"))) {
            summary.load(in);
        }
        assertThat(summary).containsEntry("files", "1").containsEntry("findings", "1").containsEntry("declined", "0");
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    @Test
    void refusesAComparisonWithoutBothOfItsFiles() throws IOException {
        Path source = Files.writeString(build.resolve("After.java"), UNREPAIRED);
        for (String pair : List.of("Before.java=", "=After.java", "After.java")) {
            HumanizerWork.Parameters parameters = parameters();
            parameters.getFiles().from(source.toFile());
            parameters.getComparisons().set(List.of(pair));

            assertThatThrownBy(() -> work(parameters).execute())
            .as(pair).isInstanceOf(IllegalArgumentException.class).hasMessage("--compare takes before=after");
        }
        assertThat(build.resolve("reports")).doesNotExist();
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    @Test
    void reportsAReportDestinationBlockedByAFile() throws IOException {
        Path source = Files.writeString(build.resolve("T.java"), UNREPAIRED);
        Path blocked = Files.writeString(build.resolve("blocked"), "sentinel\n");
        HumanizerWork.Parameters parameters = parameters();
        parameters.getFiles().from(source.toFile());
        parameters.getTextReport().set(blocked.resolve("check.txt").toFile());

        assertThatThrownBy(() -> work(parameters).execute())
        .isInstanceOf(UncheckedIOException.class).hasMessageContaining(blocked.toString());

        assertThat(Files.readString(blocked)).isEqualTo("sentinel\n");
        assertThat(Files.readString(source)).isEqualTo(UNREPAIRED);
    }

    /**
     * The parameters of a check of the build root, without a settings file, with reports under {@code reports}.
     *
     * @return the parameters, without files
     */
    private HumanizerWork.Parameters parameters() {
        Project project = ProjectBuilder.builder().withProjectDir(build.toFile()).build();
        HumanizerWork.Parameters parameters = project.getObjects().newInstance(HumanizerWork.Parameters.class);
        parameters.getMode().set("CHECK");
        parameters.getRoot().set(build.toFile());
        parameters.getProjectDirectory().set(build.toFile());
        parameters.getSettings().set(Map.of("max-line-length", "120"));
        parameters.getSourceLevel().set(0);
        parameters.getRepairTaskPath().set(":humanizerRepair");
        parameters.getBrief().set(true);
        parameters.getLineRanges().set(List.of());
        parameters.getComparisons().set(List.of());
        parameters.getTextReport().set(build.resolve("reports/check.txt").toFile());
        parameters.getJsonReport().set(build.resolve("reports/check.json").toFile());
        parameters.getSummary().set(build.resolve("reports/check-summary.properties").toFile());
        return parameters;
    }

    /**
     * The worker action with the given parameters, as Gradle's worker API would instantiate it.
     *
     * @param parameters the parameters
     *
     * @return the action
     */
    private static HumanizerWork work(HumanizerWork.Parameters parameters) {
        return new HumanizerWork() {
            @Override
            public HumanizerWork.Parameters getParameters() {
                return parameters;
            }
        };
    }
}
