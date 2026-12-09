// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import java.util.Objects;

/**
 * One violation of a rule, as reported.
 *
 * @param rule
 *     the rule's identifier
 *
 * @param start
 *     the offset where the violation's range starts
 *
 * @param end
 *     the offset after the range
 *
 * @param line
 *     the 1-based line of the start
 *
 * @param column
 *     the 1-based column of the start, in UTF-16 characters, a tab counting as one
 *
 * @param message
 *     what is wrong here; {@link #describe()} adds why it matters and what to do
 *
 * @param repairable
 *     whether repair can fix it
 *
 * @param topic
 *     the explanation that fits this finding better than its rule's, such as why a comment line is not rewrapped, or
 *     {@code null} for the rule's own; {@link Explanations#of(Finding)} reads it
 */
public record Finding(
    String rule, int start, int end, int line, int column, String message, boolean repairable, String topic
) {

    /**
     * Checks the components.
     */
    public Finding {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(message, "message");
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("Invalid range " + start + "-" + end);
        }
    }

    /**
     * A finding explained by its rule's explanation.
     *
     * @param rule the rule's identifier
     * @param start the offset where the violation's range starts
     * @param end the offset after the range
     * @param line the 1-based line of the start
     * @param column the 1-based column of the start, in UTF-16 characters, a tab counting as one
     * @param message what is wrong here
     * @param repairable whether repair can fix it
     */
    public Finding(String rule, int start, int end, int line, int column, String message, boolean repairable) {
        this(rule, start, end, line, column, message, repairable, null);
    }

    /**
     * The same finding with a more specific explanation.
     *
     * @param explanation the explanation's topic
     *
     * @return the finding
     */
    public Finding withTopic(String explanation) {
        return new Finding(rule, start, end, line, column, message, repairable, explanation);
    }

    /**
     * The finding as a report for a person or an agent: where, which rule, what is wrong, why the rule exists, and what
     * to do. A repairable finding says that repair fixes it.
     *
     * @return the report, on three lines
     */
    public String describe() {
        Explanations.Explanation explanation = Explanations.of(this);
        return (
            line + ":" + column + ": " + rule + ": " + message + (repairable ? " (repair fixes this)" : "")
            + "\n    Why: " + explanation.rationale()
            + "\n    Fix: " + explanation.fix()
        );
    }
}
