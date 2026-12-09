// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.Settings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import picocli.CommandLine;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

/**
 * The settings options shared by the commands that read Java: the settings file, single settings, and the common
 * settings that have options of their own. Every other setting is accepted as {@code --<name>=<value>}.
 *
 * <p>Settings given on the command line win over the file's, and among themselves the later wins, in the order
 * written.</p>
 */
final class SettingsOptions {

    /**
     * The command this group belongs to, for usage errors.
     */
    @Spec(Spec.Target.MIXEE)
    private CommandSpec command;

    /**
     * The settings file given with {@code --config}, if any.
     */
    @Option(
        names = "--config",
        paramLabel = "<file>",

        description = "Read a settings file. Defaults to the nearest config/humanizer.yml or equivalent in the"
        + " current directory or a parent up to the repository root."
    )
    private Path config;

    /**
     * Settings given on the command line, in the order written.
     */
    private final Map<String, String> overrides = new LinkedHashMap<>();

    /**
     * Creates the group; picocli fills it.
     */
    SettingsOptions() {
        // Filled by picocli.
    }

    /**
     * Records one {@code --set} setting.
     *
     * @param assignment the setting as {@code <name>=<value>}
     */
    @Option(
        names = "--set",
        paramLabel = "<name>=<value>",
        description = "One setting, which wins over the file; repeatable. --<name>=<value> works too."
    )
    void set(String assignment) {
        int at = assignment.indexOf('=');
        if (at <= 0) {
            throw new CommandLine.ParameterException(
                command.commandLine(), "--set takes <name>=<value>, not '" + assignment + "'"
            );
        }
        overrides.put(assignment.substring(0, at), assignment.substring(at + 1));
    }

    /**
     * Records the source level.
     *
     * @param level a Java release number, or 0 to infer it
     */
    @Option(
        names = { "--source-level", "--source" },
        paramLabel = "<level>",
        description = "The Java source level to read, such as 17; by default the running JDK's."
    )
    void sourceLevel(String level) {
        overrides.put("source-level", level);
    }

    /**
     * Records the files' encoding.
     *
     * @param charset a JVM charset name
     */
    @Option(names = "--encoding", paramLabel = "<charset>", description = "The files' encoding; UTF-8 by default.")
    void encoding(String charset) {
        overrides.put("encoding", charset);
    }

    /**
     * Adds rules to run; repeated options accumulate.
     *
     * @param ids comma-separated rule IDs
     */
    @Option(names = "--rules", paramLabel = "<id,...>", description = "Run only these rules; repeatable.")
    void rules(String ids) {
        overrides.merge("rules", ids, (first, later) -> first + "," + later);
    }

    /**
     * Adds rules to skip; repeated options accumulate.
     *
     * @param ids comma-separated rule IDs
     */
    @Option(names = "--skip-rules", paramLabel = "<id,...>", description = "Do not run these rules; repeatable.")
    void skipRules(String ids) {
        overrides.merge("skip-rules", ids, (first, later) -> first + "," + later);
    }

    /**
     * Records which lines to work on.
     *
     * @param changed all, head, index, or tree
     */
    @Option(
        names = "--changed",
        paramLabel = "all|head|index",
        description = "Work on entire files, or compare the working tree with HEAD or the Git index."
    )
    void changed(String changed) {
        overrides.put("changed", changed);
    }

    /**
     * Records a baseline directory, which selects tree comparison unless {@code --changed} says otherwise.
     *
     * @param directory the baseline directory
     */
    @Option(
        names = "--before-tree",
        paramLabel = "<directory>",
        description = "Compare relative paths against a baseline for one after directory."
    )
    void beforeTree(String directory) {
        overrides.put("before-tree", directory);
        overrides.putIfAbsent("changed", "tree");
    }

    /**
     * Records the spillover policy.
     *
     * @param spillover strict or minimal
     */
    @Option(
        names = "--spillover",
        paramLabel = "strict|minimal",
        description = "Preserve outside lines, or allow the smallest available related repair."
    )
    void spillover(String spillover) {
        overrides.put("spillover", spillover);
    }

    /**
     * Records the full-file promotion policy.
     *
     * @param fullOn both, repair, format, or never
     */
    @Option(
        names = "--full-on",
        paramLabel = "both|repair|format|never",
        description = "Control full-file promotion in partial mode."
    )
    void fullOn(String fullOn) {
        overrides.put("full-on", fullOn);
    }

    /**
     * Gives the command an option of its own name for every setting without a declared option, so that any setting
     * can be written as {@code --<name>=<value>}. They stay out of the usage text, which points to
     * {@code 2pih4j settings}.
     *
     * @param spec the command that uses this group
     */
    void addSettingOptions(CommandSpec spec) {
        TreeSet<String> names = new TreeSet<>(Settings.names().keySet());
        names.addAll(RunSettings.NAMES.keySet());
        names.addAll(ChangeSelection.SETTINGS.keySet());
        for (String name : names) {
            String option = "--" + name;
            if (spec.findOption(option) == null) {
                spec.addOption(
                    OptionSpec.builder(option)
                    .paramLabel("<value>")
                    .type(String.class)
                    .hidden(true)
                    .description("The setting '" + name + "'.")
                    .setter(new SettingSetter(name))
                    .build()
                );
            }
        }
    }

    /**
     * The settings file to read: the one given, or the nearest one found.
     *
     * @return the settings file, or {@code null} when there is none
     */
    Path settingsFile() {
        return config != null ? config : ConfigFile.findUp(Path.of("").toAbsolutePath());
    }

    /**
     * Merges the settings, the file's first and then the command line's, which win.
     *
     * @return the settings
     *
     * @throws IOException when the settings file cannot be read
     */
    RunSettings settings() throws IOException {
        Map<String, String> settings = new LinkedHashMap<>();
        Path file = settingsFile();
        if (file != null) {
            settings.putAll(ConfigFile.read(file));
        }
        settings.putAll(overrides);
        return RunSettings.parse(settings, 0);
    }

    /**
     * Records one setting given as an option of its own name.
     */
    private final class SettingSetter implements CommandLine.Model.ISetter {

        /**
         * The setting's name.
         */
        private final String name;

        /**
         * Creates the setter.
         *
         * @param name the setting's name
         */
        SettingSetter(String name) {
            this.name = name;
        }

        /**
         * Records the value; picocli may first pass the absent initial value, which is ignored.
         *
         * @param value the value written on the command line
         * @param <T> the value's type, always text
         *
         * @return {@code null}, as no previous value is kept
         */
        @Override
        public <T> T set(T value) {
            if (value != null) {
                overrides.put(name, value.toString());
            }
            return null;
        }
    }
}
