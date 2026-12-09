// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.ReadOptions;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Syntax;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Shared helpers of the engine's tests.
 */
public final class Texts {

    private Texts() {
        // Static methods only.
    }

    /**
     * The configuration most tests use, so that each tests its own rule: the defaults with 120 columns, braces allowed
     * on their own line, no configurable space judged except inside one-line bodies, and empty blank lines.
     */
    public static final Configuration BASE = (
        Configuration.defaults().toBuilder()
        .maxLineLength(120)
        .bodyBraceOwnLine(Configuration.OwnLine.ALLOWED)
        .initializerBraceOwnLine(Configuration.OwnLine.ALLOWED)
        .spaces(new Configuration.Spaces(
            Configuration.Spacing.ANY,
            Configuration.Spacing.REQUIRED,
            Configuration.Spacing.ANY,
            Configuration.Spacing.ANY,
            Configuration.Spacing.ANY,
            Configuration.Spacing.ANY,
            Configuration.Spacing.ANY,
            Configuration.Spacing.ANY,
            Configuration.Spacing.ANY
        ))
        .blankLines(Configuration.BlankLines.EMPTY)
        .build()
    );

    /**
     * The model of a text, which must be read.
     *
     * @param text the source text
     *
     * @return the model
     */
    public static SourceModel model(String text) {
        return model(text, "T.java");
    }

    /**
     * The model of a text read under a file name, which must be read.
     *
     * @param text the source text
     * @param fileName the file name it is read under
     *
     * @return the model
     */
    public static SourceModel model(String text, String fileName) {
        Outcome outcome = Syntax.read(text.getBytes(StandardCharsets.UTF_8), ReadOptions.of(fileName));
        if (outcome instanceof Outcome.Declined declined) {
            throw new AssertionError("declined: " + declined.reason());
        }
        return ((Outcome.Read) outcome).model();
    }

    /**
     * The layout of a text under the default configuration.
     *
     * @param text the source text
     *
     * @return the layout
     */
    public static Layout layout(String text) {
        return new Layout(model(text), BASE);
    }

    /**
     * The text after repairing it with rules under a configuration.
     *
     * @param text the source text
     * @param config the configuration
     * @param rules the rules to apply
     *
     * @return the repaired text
     */
    public static String repair(String text, Configuration config, List<Rule> rules) {
        return new Engine(config, rules).repair(model(text)).model().text();
    }

    /**
     * The text after repairing it with one rule under the default configuration.
     *
     * @param text the source text
     * @param rule the rule to apply
     *
     * @return the repaired text
     */
    public static String repair(String text, Rule rule) {
        return repair(text, BASE, List.of(rule));
    }

    /**
     * The findings of one rule under the default configuration.
     *
     * @param text the source text
     * @param rule the rule to run
     *
     * @return the findings
     */
    public static List<Finding> check(String text, Rule rule) {
        return new Engine(BASE, List.of(rule)).check(model(text));
    }

    /**
     * The findings of one rule under a configuration.
     *
     * @param text the source text
     * @param config the configuration
     * @param rule the rule to run
     *
     * @return the findings
     */
    public static List<Finding> check(String text, Configuration config, Rule rule) {
        return new Engine(config, List.of(rule)).check(model(text));
    }
}
