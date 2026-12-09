// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.gradle;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;
import org.gradle.jvm.toolchain.JavaLauncher;

/**
 * The {@code humanizer} block of a build script: the settings the plugin's tasks apply, and how they run.
 *
 * <p>Settings have the names of the formatting contract, such as {@code max-line-length}, and come from a settings
 * file, then from {@link #getSettings()}, which wins:
 * <pre>
 * humanizer {
 *     setting("max-line-length", 120)
 *     setting("indent", "tab")
 * }
 * </pre>
 * Unknown names and values fail the task with a message that lists the accepted ones.
 */
public abstract class TwoPiHumanizerExtension {

    /**
     * The settings file. Defaults to {@code config/humanizer.yml} or its equivalent in the project, then the build
     * root.
     *
     * @return the file
     */
    public abstract RegularFileProperty getConfigFile();

    /**
     * Settings by the contract's names, which win over the settings file.
     *
     * @return the settings
     */
    public abstract MapProperty<String, String> getSettings();

    /**
     * Sets one setting, for build scripts: {@code setting("max-line-length", 120)}.
     *
     * @param name the contract's name of the setting
     * @param value its value; numbers and words are both written as they read
     */
    public void setting(String name, Object value) {
        getSettings().put(name, String.valueOf(value));
    }

    /**
     * Overrides the Java source level. When unset, the settings file or the project's Java configuration supplies it.
     *
     * @return the level
     */
    public abstract Property<Integer> getSourceLevel();

    /**
     * Overrides the source-file charset, which defaults to UTF-8.
     */
    public abstract Property<String> getEncoding();

    /**
     * The JDK that runs the engine. It must be a JDK at least as new as the source level, since javac reads only up to
     * its own version. By default the JDK that runs Gradle when it is at least version 25, otherwise a JDK 25 from the
     * project's toolchains.
     *
     * @return the launcher
     */
    public abstract Property<JavaLauncher> getJavaLauncher();

    /**
     * The identifiers of the only rules to run; all rules when empty. {@code 2pih4j rules} on the command line lists
     * them.
     *
     * @return the rules
     */
    public abstract ListProperty<String> getRules();

    /**
     * The identifiers of rules not to run.
     *
     * @return the rules
     */
    public abstract ListProperty<String> getSkipRules();

    /**
     * Whether {@code humanizerCheck} reports findings without failing the build. False by default.
     *
     * @return whether failures are ignored
     */
    public abstract Property<Boolean> getIgnoreFailures();

    /**
     * Source directories or trees to consider. Defaults to all Java source sets.
     */
    public abstract ConfigurableFileCollection getSources();

    /**
     * Includes materialized Java under the project's Gradle build directory when true.
     */
    public abstract Property<Boolean> getIncludeGenerated();

    /**
     * Ant-style paths to exclude, relative to the Java project.
     */
    public abstract ListProperty<String> getExcludes();

    /**
     * Excludes paths from all 2pi Code Humanizer source tasks for this project.
     *
     * @param patterns Ant-style paths relative to the Java project
     */
    public void exclude(String... patterns) {
        getExcludes().addAll(patterns);
    }

    Map<String, String> overrides() {
        Map<String, String> settings = new LinkedHashMap<>(getSettings().get());
        putTypedSettings(
            settings,
            getSourceLevel().getOrNull(),
            getEncoding().getOrNull(),
            getRules().getOrNull(),
            getSkipRules().getOrNull()
        );
        return settings;
    }

    static void putTypedSettings(
        Map<String, String> settings, Integer source, String encoding, List<String> rules, List<String> skip
    ) {
        if (source != null) {
            settings.put("source-level", source.toString());
        }
        if (encoding != null) {
            settings.put("encoding", encoding);
        }
        if (rules != null) {
            settings.put("rules", String.join(",", rules));
        }
        if (skip != null) {
            settings.put("skip-rules", String.join(",", skip));
        }
    }
}
