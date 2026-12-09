// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

/**
 * A string, character, or text block literal found by the lexer.
 *
 * @param kind the literal's kind
 * @param start the raw offset of its opening quote
 * @param end the raw offset after its closing quote
 */
public record Literal(Kind kind, int start, int end) implements Span {

    /**
     * The kinds of literal.
     */
    public enum Kind {
        /**
         * A string literal.
         */
        STRING,

        /**
         * A character literal.
         */
        CHARACTER,

        /**
         * A text block.
         */
        TEXT_BLOCK,
    }
}
