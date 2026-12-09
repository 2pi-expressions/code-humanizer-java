// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.Explanations;
import com.twopiexpressions.humanizer.java.engine.Settings;
import java.io.PrintStream;

/**
 * What the Humanizer can tell about itself without reading Java: its rules, its settings and its version. The
 * command line's {@code rules}, {@code settings} and {@code version} commands and the Gradle plugin's tasks of those
 * names print the same text.
 */
public final class Information {

    /**
     * Not instantiable: static members only.
     */
    private Information() {
        // Static members only.
    }

    /**
     * Prints each rule with why it exists and how to satisfy it.
     *
     * @param out where the list goes
     */
    public static void printRules(PrintStream out) {
        for (String id : Runner.ruleIds()) {
            Explanations.Explanation explanation = Explanations.of(id);
            out.println(id);
            out.println("    Why: " + explanation.rationale());
            out.println("    Fix: " + explanation.fix());
        }
    }

    /**
     * Prints each setting with the values it takes.
     *
     * @param out where the list goes
     */
    public static void printSettings(PrintStream out) {
        Settings.names().forEach((name, values) -> out.println(name + ": " + values));
        RunSettings.NAMES.forEach((name, values) -> out.println(name + ": " + values));
        ChangeSelection.SETTINGS.keySet().stream().sorted().forEach(
            name -> out.println(name + ": " + ChangeSelection.SETTINGS.get(name))
        );
    }

    /**
     * Returns the version line: the command's name and its version from the jar's manifest.
     *
     * @return the version line, which names a development build when no manifest gives a version
     */
    public static String versionLine() {
        String version = Information.class.getPackage().getImplementationVersion();
        return "2pih4j " + (version == null ? "(development build)" : version);
    }
}
