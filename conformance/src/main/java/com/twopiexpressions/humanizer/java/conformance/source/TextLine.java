// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import java.util.ArrayList;
import java.util.List;

/**
 * One line of a text, as offsets into it.
 *
 * @param start the offset of the line's first character
 * @param contentEnd the offset of its terminator, or of the text's end
 * @param end the offset after its terminator
 */
public record TextLine(int start, int contentEnd, int end) {

    /**
     * Splits a text into lines at CR, LF, and CRLF.
     *
     * @param text the text
     */
    public static List<TextLine> split(String text) {
        List<TextLine> lines = new ArrayList<>();
        int start = 0;
        int i = 0;

        while (i < text.length()) {
            char c = text.charAt(i);

            if (c == '\n' || c == '\r') {
                int contentEnd = i;
                boolean crlf = c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n';
                i += crlf ? 2 : 1;
                lines.add(new TextLine(start, contentEnd, i));
                start = i;
            } else {
                i++;
            }
        }
        if (start < text.length()) {
            lines.add(new TextLine(start, text.length(), text.length()));
        }
        return lines;
    }

    /**
     * The index of the line holding an offset, or -1 when there are no lines.
     *
     * @param lines the lines
     * @param offset the offset
     */
    public static int indexAt(List<TextLine> lines, int offset) {
        int low = 0;
        int high = lines.size() - 1;
        int found = -1;

        while (low <= high) {
            int middle = (low + high) >>> 1;

            if (lines.get(middle).start() <= offset) {
                found = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found;
    }

    /**
     * The line without its terminator.
     *
     * @param text the text
     */
    public String content(String text) {
        return text.substring(start, contentEnd);
    }

    /**
     * The line's terminator; empty for a last line without one.
     *
     * @param text the text
     */
    public String terminator(String text) {
        return text.substring(contentEnd, end);
    }
}
