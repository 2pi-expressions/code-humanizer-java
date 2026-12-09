// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

/**
 * A comment found by the lexer.
 *
 * @param kind the comment's kind
 * @param start the raw offset of its first character
 * @param end the raw offset after its last character
 * @param text its text after Unicode escape translation, markers included
 */
public record Comment(Kind kind, int start, int end, String text) implements Span {

    /**
     * The kinds of comment.
     */
    public enum Kind {
        /**
         * A comment starting with {@code //} but not {@code ///}.
         */
        LINE,

        /**
         * A comment starting with {@code ///}, which may be part of a Markdown doc comment.
         */
        MARKDOWN,

        /**
         * A traditional comment that is not a doc comment.
         */
        BLOCK,

        /**
         * A traditional comment starting with {@code /**}, including {@code /**}{@code /}.
         */
        DOC,
    }
}
