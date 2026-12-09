// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import java.util.List;

/**
 * The comments and literals of a text, each list sorted by offset.
 *
 * @param comments the comments
 * @param literals the string, character, and text block literals
 */
public record Lexed(List<Comment> comments, List<Literal> literals) {

    /**
     * Copies the lists.
     */
    public Lexed {
        comments = List.copyOf(comments);
        literals = List.copyOf(literals);
    }

    /**
     * Whether an offset lies strictly inside a text block.
     *
     * @param offset the offset
     */
    public boolean insideTextBlock(int offset) {
        return Span.enclosing(literals, offset).filter(
            literal -> literal.kind() == Literal.Kind.TEXT_BLOCK
        ).isPresent();
    }

    /**
     * Whether an offset lies strictly inside a traditional comment.
     *
     * @param offset the offset
     */
    public boolean insideBlockComment(int offset) {
        return (
            Span.enclosing(comments, offset)
            .filter(comment -> comment.kind() == Comment.Kind.BLOCK || comment.kind() == Comment.Kind.DOC)
            .isPresent()
        );
    }
}
