// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.util.Objects;

/**
 * A replacement of a range of the original text; an empty range is an insertion. Both ends must be token boundaries.
 *
 * @param start the first offset replaced
 * @param end the offset after the last replaced
 * @param replacement the new text
 */
public record Edit(int start, int end, String replacement) {

    /**
     * Checks the range and the replacement.
     */
    public Edit {
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("Invalid range " + start + "-" + end);
        }
        Objects.requireNonNull(replacement, "replacement");
    }

    /**
     * An insertion.
     *
     * @param offset where to insert
     * @param text what to insert
     *
     * @return the edit
     */
    public static Edit insert(int offset, String text) {
        return new Edit(offset, offset, text);
    }
}
