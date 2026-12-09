// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import com.twopiexpressions.humanizer.java.cli.ConfigFile;
import com.twopiexpressions.humanizer.java.cli.Information;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * Build-level configuration and reference commands that need no compiler.
 */
@DisableCachingByDefault(because = "Prints information or initializes local configuration")
public abstract class HumanizerInfo extends DefaultTask {

    @Internal
    public abstract Property<String> getCommand();

    @Internal
    public abstract DirectoryProperty getProjectLocation();

    @Internal
    public abstract RegularFileProperty getConfigFile();

    /**
     * Runs the configured command inside Gradle.
     */
    @TaskAction
    public void show() {
        String command = getCommand().get();
        if (command.equals("init")) {
            initialize();
            return;
        }
        if (command.equals("help")) {
            getLogger().lifecycle("""
                the 2pi Code Humanizer Gradle tasks
                  humanizerInit         Create the shared settings template
                  humanizerCheck        Check maintained Java sources
                  humanizerRepair       Repair Java or preview copies with --out <directory>
                  humanizerStatistics   Report physical and enforced widths per Java module
                  humanizerSkill        Refresh project agent instructions
                  humanizerRules        List rules and explanations
                  humanizerSettings     List settings and accepted values
                  humanizerHelp         Show this help
                  humanizerVersion      Show the plugin version
                Check and repair support --format text|json, --brief and --report-directory <directory>.
                Statistics default to plain text. Use --format markdown for a Markdown report.
                Select changed lines with --changed=head or --changed=index. Use --reformat on humanizerRepair
                to normalize optional spacing around operators as well as repairing violations.
                Use help --task <task> for Gradle's task option reference.
                """.stripTrailing());
            return;
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream destination = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            switch (command) {
                case "rules" -> Information.printRules(destination);
                case "settings" -> Information.printSettings(destination);
                case "version" -> destination.println(Information.versionLine());
                default -> throw new IllegalArgumentException("Unknown Humanizer information command: " + command);
            }
        }
        getLogger().lifecycle(output.toString(StandardCharsets.UTF_8).stripTrailing());
    }

    private void initialize() {
        Path directory = getProjectLocation().get().getAsFile().toPath();
        if (getConfigFile().isPresent()) {
            Path settings = getConfigFile().get().getAsFile().toPath();
            if (Files.isRegularFile(settings)) {
                getLogger().lifecycle("2pi Code Humanizer settings at " + settings);
                return;
            }
        }
        Path settings = getConfigFile().map(file -> file.getAsFile().toPath()).getOrElse(
            directory.resolve(ConfigFile.DEFAULT_PATH)
        );
        try {
            ConfigFile.initialize(settings);
            getLogger().lifecycle("2pi Code Humanizer settings at " + settings);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
