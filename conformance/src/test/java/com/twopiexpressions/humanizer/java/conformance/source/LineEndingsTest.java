// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LineEndingsTest {

    @Test
    void countsEachStyle() {
        LineEndings endings = LineEndings.of("a\nb\r\nc\rd");

        assertThat(endings).isEqualTo(new LineEndings(1, 1, 1, false));
        assertThat(endings.styles()).containsExactly("CR", "CRLF", "LF");
        assertThat(endings.uniform()).isFalse();
    }

    @Test
    void recognizesAUniformFileWithAFinalLineEnding() {
        LineEndings endings = LineEndings.of("a\r\nb\r\n");

        assertThat(endings.styles()).containsExactly("CRLF");
        assertThat(endings.uniform()).isTrue();
        assertThat(endings.finalLineEnding()).isTrue();
    }

    @Test
    void anEmptyTextHasNoStyle() {
        assertThat(LineEndings.of("").styles()).isEmpty();
        assertThat(LineEndings.of("").finalLineEnding()).isFalse();
    }
}
