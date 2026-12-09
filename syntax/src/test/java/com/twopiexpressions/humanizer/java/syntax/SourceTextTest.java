// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class SourceTextTest {

    private static final byte[] BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

    @Test
    void keepsTheByteOrderMarkOutsideTheTextAndRestoresIt() throws Exception {
        byte[] bytes = concat(BOM, "class T {}\n".getBytes(StandardCharsets.UTF_8));
        SourceText source = SourceText.decode(bytes, StandardCharsets.UTF_8);

        assertThat(source.text()).isEqualTo("class T {}\n");
        assertThat(source.bom()).isTrue();
        assertThat(source.encode(source.text())).isEqualTo(bytes);
    }

    @Test
    void rejectsMalformedUtf8() {
        byte[] bytes = { 'c', 'l', (byte) 0xC3, 'a' };

        assertThatThrownBy(() -> SourceText.decode(bytes, StandardCharsets.UTF_8)).isInstanceOf(
            CharacterCodingException.class
        );
    }

    @Test
    void roundTripsIso88591() throws Exception {
        byte[] bytes = "class T { String s = \"é\"; }\n".getBytes(StandardCharsets.ISO_8859_1);
        SourceText source = SourceText.decode(bytes, StandardCharsets.ISO_8859_1);

        assertThat(source.text()).contains("é");
        assertThat(source.encode(source.text())).isEqualTo(bytes);
    }

    @Test
    void encodesNewTextWithTheSameCharsetAndMark() throws Exception {
        SourceText source = SourceText.decode(
            concat(BOM, "a".getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8
        );

        assertThat(source.encode("bé")).isEqualTo(concat(BOM, "bé".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void refusesDecodableBytesWhoseCharsetWouldInsertAMark() {
        byte[] unmarked = "class T {}".getBytes(StandardCharsets.UTF_16BE);

        assertThatThrownBy(() -> SourceText.decode(unmarked, StandardCharsets.UTF_16)).isInstanceOf(
            CharacterCodingException.class
        );
    }

    @Test
    void rejectsReplacementTextTheOriginalCharsetCannotRepresent() throws Exception {
        SourceText source = SourceText.decode(new byte[]{ 'a' }, StandardCharsets.US_ASCII);

        assertThatThrownBy(() -> source.encode("é")).isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("US-ASCII");
    }

    @Test
    void roundTripsShortAndNearMarkUtf8Sequences() throws Exception {
        for (String text : new String[]{ "", "a", "\uFE00", "\uFEC0" }) {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            SourceText decoded = SourceText.decode(bytes, StandardCharsets.UTF_8);
            assertThat(decoded.bom()).isFalse();
            assertThat(decoded.encode(decoded.text())).isEqualTo(bytes);
        }
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = new byte[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
