// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class JavaSourceTest {

    private static final byte[] WITH_BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'x', '\n' };

    @Test
    void separatesTheByteOrderMarkFromTheText() {
        JavaSource source = JavaSource.decode(WITH_BOM);

        assertThat(source.bom()).isTrue();
        assertThat(source.text()).isEqualTo("x\n");
        assertThat(source.encode()).isEqualTo(WITH_BOM);
    }

    @Test
    void decodesTextWithoutAByteOrderMark() {
        byte[] bytes = "größe".getBytes(StandardCharsets.UTF_8);
        JavaSource source = JavaSource.decode(bytes);

        assertThat(source.bom()).isFalse();
        assertThat(source.text()).isEqualTo("größe");
        assertThat(source.encode()).isEqualTo(bytes);
        assertThat(source.withText("y").encode()).isEqualTo(new byte[] { 'y' });
    }

    @Test
    void validatesUtf8() {
        assertThat(JavaSource.isValidUtf8("ß".getBytes(StandardCharsets.UTF_8))).isTrue();
        assertThat(JavaSource.isValidUtf8(new byte[] { (byte) 0xFF })).isFalse();
        assertThat(JavaSource.isValidUtf8(new byte[] { (byte) 0xC3 })).isFalse();
    }

    @Test
    void distinguishesShortAndNearMarkBytesFromAnActualMark() {
        for (String text : new String[] { "", "a", "\uFEFA", "\uFE80" }) {
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            assertThat(JavaSource.hasBom(bytes)).as(text).isFalse();
            assertThat(JavaSource.decode(bytes).encode()).isEqualTo(bytes);
        }
    }
}
