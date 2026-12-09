// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {

    @TempDir Path root;

    @Test
    void rejectsAnUnsupportedExtensionAndPreservesAnUnpairedYamlQuote() throws IOException {
        Path unknown = Files.writeString(root.resolve("humanizer.txt"), "indent: 4\n");
        Path yaml = Files.writeString(root.resolve("humanizer.yml"), "before-tree: 'draft\"\nencoding: \"UTF-8'\n");

        assertThatThrownBy(() -> ConfigFile.read(unknown)).isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(unknown.toString());

        assertThat(ConfigFile.read(yaml)).containsEntry("before-tree", "'draft\"").containsEntry(
            "encoding", "\"UTF-8'"
        );
    }

    @Test
    void readsFlatYamlWithoutStrippingAQuotedCommentMarker() throws IOException {
        Path file = root.resolve("humanizer.yaml");
        Files.writeString(file, """
            ---
            before-tree: "with#hash" # comment
            rules: 'line-length, whitespace' # comment
            indent: 2
            indent: 4
            """);

        assertThat(ConfigFile.read(file)).containsOnly(
            java.util.Map.entry("before-tree", "with#hash"),
            java.util.Map.entry("rules", "line-length, whitespace"),
            java.util.Map.entry("indent", "4")
        );

        Files.writeString(file, "# header\nindent 4\n");

        assertThatThrownBy(() -> ConfigFile.read(file)).isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(file + ":2: expected 'name: value'");
    }

    @Test
    void stopsParentConfigurationSearchAtTheGitBoundary() throws IOException {
        Files.writeString(root.resolve("humanizer.yml"), "indent: 2\n");
        Path repository = Files.createDirectory(root.resolve("repo"));
        Files.writeString(repository.resolve(".git"), "gitdir: elsewhere\n");
        Path sources = Files.createDirectory(repository.resolve("src"));

        assertThat(ConfigFile.findUp(sources)).isNull();
        Path settings = Files.writeString(repository.resolve(".humanizer.properties"), "indent=4\n");
        assertThat(ConfigFile.findUp(sources)).isEqualTo(settings);
        assertThat(ConfigFile.read(settings)).containsEntry("indent", "4");
    }

    @Test
    void initializesOnlyAbsentYamlFiles() throws IOException {
        Path existing = Files.writeString(root.resolve("existing.yml"), "# Own settings\nindent: 3\n");
        assertThat(ConfigFile.initialize(existing)).isFalse();
        assertThat(Files.readString(existing)).isEqualTo("# Own settings\nindent: 3\n");

        Path directory = Files.createDirectory(root.resolve("blocked.yaml"));
        assertThatThrownBy(() -> ConfigFile.initialize(directory)).isInstanceOf(FileAlreadyExistsException.class);
        assertThat(directory).isDirectory();

        Path invalid = root.resolve("settings.properties");

        assertThatThrownBy(() -> ConfigFile.initialize(invalid)).isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("must end in .yml or .yaml");

        assertThat(invalid).doesNotExist();
    }
}
