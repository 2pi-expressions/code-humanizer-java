// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

/**
 * What a significant token does in the element that owns it. Trivia have no role.
 */
public enum Role {
    /**
     * A keyword of the element, such as {@code if}, {@code else}, {@code class}, or a contextual {@code var}.
     */
    KEYWORD,

    /**
     * A modifier, such as {@code public} or {@code non-sealed}.
     */
    MODIFIER,

    /**
     * A name javac records without a position, such as a method's name.
     */
    NAME,

    /**
     * An operator, such as {@code +}, {@code =}, or {@code ?}.
     */
    OPERATOR,

    /**
     * An opening bracket: {@code (}, {@code [}, <code>{</code>, or {@code <}.
     */
    OPEN,

    /**
     * A closing bracket: {@code )}, {@code ]}, <code>}</code>, or {@code >}.
     */
    CLOSE,

    /**
     * A {@code ,} between the members of a list.
     */
    SEPARATOR,

    /**
     * A {@code ;} that ends a statement, declaration, or list.
     */
    TERMINATOR,

    /**
     * Other punctuation, such as {@code .}, {@code ::}, {@code ...}, {@code @}, {@code ->}, or {@code :}.
     */
    PUNCTUATION,

    /**
     * A literal.
     */
    LITERAL,
}
