// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

/**
 * What a token is, lexically.
 */
public enum TokenKind {
    /**
     * A run of spaces, tabs, and form feeds.
     */
    WHITESPACE(true),

    /**
     * A line terminator: LF, CR, or CRLF.
     */
    LINE_TERMINATOR(true),

    /**
     * A comment from {@code //} to the end of its line.
     */
    LINE_COMMENT(true),

    /**
     * A comment between {@code /*} and its end, other than a doc comment.
     */
    BLOCK_COMMENT(true),

    /**
     * A comment starting with {@code /**}, as javac reads it, even {@code /**}{@code /}.
     */
    DOC_COMMENT(true),

    /**
     * One line of a Markdown doc comment, starting with {@code ///}.
     */
    MARKDOWN_COMMENT(true),

    /**
     * An identifier, including contextual keywords such as {@code var} and {@code record}.
     */
    IDENTIFIER(false),

    /**
     * A reserved keyword, {@code true}, {@code false}, {@code null}, or {@code non-sealed}.
     */
    KEYWORD(false),

    /**
     * An operator or separator.
     */
    OPERATOR(false),

    /**
     * A literal, as one token.
     */
    LITERAL(false),

    /**
     * A Control-Z as the last character of the file.
     */
    CONTROL_Z(true);

    private final boolean trivia;

    /**
     * Creates a kind.
     *
     * @param trivia whether tokens of the kind are trivia: whitespace, line terminators, and comments
     */
    TokenKind(boolean trivia) {
        this.trivia = trivia;
    }

    /**
     * Whether tokens of this kind are trivia, which carry no syntax: whitespace, line terminators, comments, and a
     * final Control-Z.
     *
     * @return whether this kind is trivia
     */
    public boolean isTrivia() {
        return trivia;
    }

    /**
     * Whether tokens of this kind are comments.
     *
     * @return whether this kind is a comment
     */
    public boolean isComment() {
        return this == LINE_COMMENT || this == BLOCK_COMMENT || this == DOC_COMMENT || this == MARKDOWN_COMMENT;
    }
}
