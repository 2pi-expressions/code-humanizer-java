// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunnerCycleTest {

    @TempDir
    Path directory;

    @Test
    void aCycleThroughTheInputLeavesTheWorkingFileUntouched() throws IOException {
        Path fixture = Path.of(
            System.getProperty("humanizer.repoRoot"), "cli/src/test/fixtures/repair-cycles/AdjacentInitializers.java"
        );
        byte[] original = ("\uFEFF" + Files.readString(fixture).replace("\n", "\r\n")).getBytes(StandardCharsets.UTF_8);
        Path file = directory.resolve(fixture.getFileName());
        Files.write(file, original);
        Files.setLastModifiedTime(file, FileTime.from(Instant.parse("2026-01-08T09:00:00Z")));
        FileTime modified = Files.getLastModifiedTime(file);
        var input = new Runner.Input(file, directory);

        Runner.FileResult inPlace = repair(input, null);
        assertThat(inPlace.changed()).isFalse();
        assertThat(inPlace.failure()).contains("returned to the text after pass 0", "a cycle of 3 passes");
        assertThat(inPlace.repairedBy()).isEmpty();
        assertThat(Files.readAllBytes(file)).isEqualTo(original);
        assertThat(Files.getLastModifiedTime(file)).isEqualTo(modified);

        Path output = directory.resolve("preview");
        Runner.FileResult preview = repair(input, output);
        assertThat(preview.failure()).isEqualTo(inPlace.failure());
        assertThat(preview.changed()).isFalse();
        assertThat(Files.readAllBytes(output.resolve(file.getFileName()))).isEqualTo(original);
        assertThat(Files.getLastModifiedTime(file)).isEqualTo(modified);
    }

    private static Runner.FileResult repair(Runner.Input input, Path output) throws IOException {
        var request = new Runner.Request(
            Runner.Mode.REPAIR,
            List.of(input),
            Map.of("max-line-length", "120"),
            0,
            StandardCharsets.UTF_8,
            Set.of(),
            Set.of(),
            output
        );
        return Runner.run(request).files().getFirst();
    }
}
