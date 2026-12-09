// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformers;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class GapRoundtripTest {

    @Test
    void rebuildsTheBytesExactly() {
        byte[] bom = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };
        byte[] text = "class T {\r\n\tchar c = '\\u0041'; // é\r\n\tint \\u0061bc = 1;\r\n}".getBytes(
            StandardCharsets.UTF_8
        );
        byte[] bytes = new byte[bom.length + text.length];
        System.arraycopy(bom, 0, bytes, 0, bom.length);
        System.arraycopy(text, 0, bytes, bom.length, text.length);

        TransformResult result = new GapRoundtrip().transform(HarnessSupport.unit("T.java", bytes));

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNCHANGED);
        assertThat(result.output()).isEqualTo(bytes);
    }

    @Test
    void declinesWithTheReason() {
        TransformResult result = new GapRoundtrip().transform(HarnessSupport.unit("T.java", "class T { int x = ; }\n"));

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNSUPPORTED);
        assertThat(result.detail()).startsWith("javac: 1: ");
    }

    @Test
    void readsAModuleDeclaration() {
        TransformResult result = new GapRoundtrip().transform(
            HarnessSupport.unit("module-info.java", "module m {\n}\n")
        );

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNCHANGED);
    }

    @Test
    void theHarnessFindsItByName() {
        assertThat(Transformers.byId("gap-roundtrip")).isInstanceOf(GapRoundtrip.class);
    }
}
