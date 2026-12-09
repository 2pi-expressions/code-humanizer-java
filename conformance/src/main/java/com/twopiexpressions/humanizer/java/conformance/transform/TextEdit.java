// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import java.util.Comparator;
import java.util.List;

/**
 * A replacement of a text range; an empty range is an insertion.
 *
 * @param start the first offset replaced
 * @param end the offset after the last replaced
 * @param replacement the new text
 */
public record TextEdit(int start, int end, String replacement) {

    /**
     * Applies non-overlapping edits. Insertions at one offset keep their list order.
     *
     * @param text the text
     * @param edits the edits, which do not overlap
     */
    public static String apply(String text, List<TextEdit> edits) {
        List<TextEdit> sorted = (
            edits.stream()
            .sorted(Comparator.comparingInt(TextEdit::start).thenComparingInt(TextEdit::end))
            .toList()
        );
        StringBuilder result = new StringBuilder(text.length() + 64);
        int position = 0;

        for (TextEdit edit : sorted) {
            if (edit.start() < position) {
                throw new IllegalArgumentException("Overlapping edits at offset " + edit.start());
            }
            result.append(text, position, edit.start()).append(edit.replacement());
            position = edit.end();
        }
        return result.append(text, position, text.length()).toString();
    }
}
