// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.compare;

import com.twopiexpressions.humanizer.java.conformance.source.JavaSource;
import com.twopiexpressions.humanizer.java.conformance.source.TextLine;
import java.util.List;

/**
 * The lines of a file, for showing and matching findings by line text.
 */
public final class LineText {

    private final String text;
    private final List<TextLine> lines;

    /**
     * Splits a text into lines.
     *
     * @param text the text
     */
    private LineText(String text) {
        this.text = text;
        this.lines = TextLine.split(text);
    }

    /**
     * The lines of a file's bytes.
     *
     * @param bytes the file's bytes
     */
    public static LineText of(byte[] bytes) {
        return new LineText(JavaSource.decode(bytes).text());
    }

    /**
     * The trimmed text of a 1-based line, or an empty string when there is no such line.
     *
     * @param number the number
     */
    public String line(int number) {
        return number >= 1 && number <= lines.size() ? lines.get(number - 1).content(text).strip() : "";
    }
}
