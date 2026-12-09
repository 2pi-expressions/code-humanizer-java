// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import java.util.List;
import java.util.Optional;

/**
 * A range of raw text offsets, from start (inclusive) to end (exclusive).
 */
public interface Span {

    /**
     * The first offset.
     */
    int start();

    /**
     * The offset after the last.
     */
    int end();

    /**
     * The span, from spans sorted by start and not overlapping, that strictly encloses an offset.
     *
     * @param <T> the kind of span
     * @param spans the elements
     * @param offset the offset
     */
    static <T extends Span> Optional<T> enclosing(List<T> spans, int offset) {
        int index = lastStartingBefore(spans, offset);
        return index >= 0 && spans.get(index).end() > offset ? Optional.of(spans.get(index)) : Optional.empty();
    }

    /**
     * The span, from spans sorted by start and not overlapping, that contains the character at an offset.
     *
     * @param <T> the kind of span
     * @param spans the elements
     * @param offset the offset
     */
    static <T extends Span> Optional<T> containing(List<T> spans, int offset) {
        int index = lastStartingBefore(spans, offset + 1);
        return index >= 0 && spans.get(index).end() > offset ? Optional.of(spans.get(index)) : Optional.empty();
    }

    /**
     * Whether a span, from spans sorted by start and not overlapping, overlaps a range.
     *
     * @param spans the elements
     * @param start the range's start
     * @param end the range's end
     */
    static boolean overlaps(List<? extends Span> spans, int start, int end) {
        int index = lastStartingBefore(spans, end);
        return index >= 0 && spans.get(index).end() > start;
    }

    /**
     * The last span that starts before an offset.
     *
     * @param spans the spans, sorted by start
     * @param offset the offset
     * @param <T> the kind of span
     *
     * @return its index, or -1
     */
    private static int lastStartingBefore(List<? extends Span> spans, int offset) {
        int low = 0;
        int high = spans.size() - 1;
        int found = -1;

        while (low <= high) {
            int middle = (low + high) >>> 1;

            if (spans.get(middle).start() < offset) {
                found = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found;
    }
}
