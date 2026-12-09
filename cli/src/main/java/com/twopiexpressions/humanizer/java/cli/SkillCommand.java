// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;

/**
 * {@code 2pih4j skill}: writes the agent skill for the settings.
 */
@Command(
    name = "skill",
    mixinStandardHelpOptions = true,
    versionProvider = Main.Version.class,
    description = {
        "Write an agent skill, SKILL.md, for writing Java that follows these settings the first time.",
        "Files given choose the maximum line length when it is 'auto'.",
    }
)
final class SkillCommand implements Callable<Integer> {

    /**
     * The root command, which holds the output streams.
     */
    @ParentCommand
    private Main main;

    /**
     * The settings.
     */
    @Mixin
    private SettingsOptions settingsOptions;

    /**
     * The files that choose an automatic line length.
     */
    @Mixin
    private InputOptions inputOptions;

    /**
     * The skill's directory, if not the default.
     */
    @Option(
        names = "--out",
        paramLabel = "<directory>",
        description = "The skill's directory; .agents/skills/humanizer-java, linked for other agents, by default."
    )
    private Path out;

    /**
     * Creates the command; picocli fills it.
     */
    SkillCommand() {
        // Filled by picocli.
    }

    /**
     * Writes the agent skill, with the maximum line length chosen from the given files when it is {@code auto}.
     *
     * @return the exit status
     *
     * @throws IOException when a file cannot be read or written
     */
    @Override
    public Integer call() throws IOException {
        RunSettings settings = settingsOptions.settings();
        List<Runner.Input> inputs = Runner.collect(inputOptions.paths(), inputOptions.excludes());
        Configuration config = Runner.configuration(
            settings.formatting(), inputs, settings.sourceLevel(), settings.encoding()
        );
        Path directory = out != null ? out : Path.of(".agents", "skills", Skill.NAME);
        String skill = Skill.text(config, settings, "2pih4j check <files>", "2pih4j repair <files>", null);
        if (out == null) {
            Skill.install(Path.of("."), skill, Skill.instructions("2pih4j check <files>", "2pih4j repair <files>"));
        } else {
            Skill.write(directory.resolve("SKILL.md"), skill);
        }
        main.out().println("2pih4j skill: " + directory.resolve("SKILL.md"));
        return Main.CLEAN;
    }
}
