// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.compare;

/**
 * A disagreement that is reported and triaged but does not fail a run.
 *
 * @param kind the kind of disagreement
 * @param rule the rule involved, or {@code -} when none is
 * @param line the 1-based line, or 0 when none applies
 * @param lineText the trimmed text of the line, or empty
 * @param detail a human-readable description
 */
public record Discrepancy(Kind kind, String rule, int line, String lineText, String detail) {

    /**
     * The kinds of discrepancy.
     */
    public enum Kind {
        /**
         * Only the reference checker reported the finding.
         */
        REFERENCE_ONLY,

        /**
         * Only the new checker reported the finding.
         */
        NEW_ONLY,

        /**
         * Both reported it, at different columns.
         */
        COLUMN_DIFFERS,

        /**
         * The reference checker reports something in the output that it did not report in the input.
         */
        REFERENCE_NEW_IN_OUTPUT,

        /**
         * The comments' words are all there, in another order.
         */
        COMMENT_REORDERED,
    }
}
