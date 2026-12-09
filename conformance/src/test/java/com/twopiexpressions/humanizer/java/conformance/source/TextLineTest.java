// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextLineTest {

    private static final String TEXT = "a\r\nb\n\nc";

    @Test
    void splitsLinesWithTheirTerminators() {
        List<TextLine> lines = TextLine.split(TEXT);

        assertThat(lines).containsExactly(
            new TextLine(0, 1, 3),
            new TextLine(3, 4, 5),
            new TextLine(5, 5, 6),
            new TextLine(6, 7, 7)
        );
        assertThat(lines).extracting(line -> line.terminator(TEXT)).containsExactly("\r\n", "\n", "\n", "");
        assertThat(lines).extracting(line -> line.content(TEXT)).containsExactly("a", "b", "", "c");
    }

    @Test
    void findsTheLineHoldingAnOffset() {
        List<TextLine> lines = TextLine.split(TEXT);

        assertThat(TextLine.indexAt(lines, 0)).isZero();
        assertThat(TextLine.indexAt(lines, 2)).isZero();
        assertThat(TextLine.indexAt(lines, 3)).isEqualTo(1);
        assertThat(TextLine.indexAt(lines, 7)).isEqualTo(3);
    }
}
