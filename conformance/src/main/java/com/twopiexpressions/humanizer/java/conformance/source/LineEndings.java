// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import java.util.Set;
import java.util.TreeSet;

/**
 * The line terminators of a text.
 *
 * @param lf the number of LF terminators
 * @param crlf the number of CRLF terminators
 * @param cr the number of lone CR terminators
 * @param finalLineEnding whether the text ends with a terminator
 */
public record LineEndings(int lf, int crlf, int cr, boolean finalLineEnding) {

    /**
     * Counts the terminators of a text.
     *
     * @param text the text
     */
    public static LineEndings of(String text) {
        int lf = 0;
        int crlf = 0;
        int cr = 0;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                crlf++;
                i++;
            } else if (c == '\r') {
                cr++;
            } else if (c == '\n') {
                lf++;
            }
        }
        boolean last = text.endsWith("\n") || text.endsWith("\r");
        return new LineEndings(lf, crlf, cr, last);
    }

    /**
     * The styles present, from {@code CR}, {@code CRLF}, and {@code LF}.
     */
    public Set<String> styles() {
        Set<String> styles = new TreeSet<>();

        if (lf > 0) {
            styles.add("LF");
        }
        if (crlf > 0) {
            styles.add("CRLF");
        }
        if (cr > 0) {
            styles.add("CR");
        }
        return styles;
    }

    /**
     * Whether exactly one style is present.
     */
    public boolean uniform() {
        return styles().size() == 1;
    }
}
