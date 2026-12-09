// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.apply;
import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.failures;
import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.unit;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RetabTest {

    @Test
    void rewritesLeadingWhitespaceToTabsAtTheSameColumn() {
        assertThat(apply(new Retab(), "class T {\n    int a;\n      int b;\n\t  int c;\n}\n"))
        .isEqualTo("class T {\n\tint a;\n\t  int b;\n\t  int c;\n}\n");
    }

    @Test
    void leavesTextBlockContentAlone() {
        assertThat(apply(new Retab(), "class T {\n    String s = \"\"\"\n        a\n        \"\"\";\n}\n"))
        .isEqualTo("class T {\n\tString s = \"\"\"\n        a\n        \"\"\";\n}\n");
    }

    @Test
    void reindentsBlockCommentLines() {
        assertThat(apply(new Retab(), "class T {\n    /*\n     * x\n     */\n}\n"))
        .isEqualTo("class T {\n\t/*\n\t * x\n\t */\n}\n");
    }

    @Test
    void doesNotSupportUnparsableInput() {
        assertThat(new Retab().transform(unit("class T {")).status()).isEqualTo(TransformResult.Status.UNSUPPORTED);
    }

    @Test
    void preservesTheOriginalBytesWhenTheSourceIsNotUtf8() {
        var source = unit("class T {}\n");
        byte[] invalid = { (byte) 0xC3, 'x' };

        TransformResult result = new Retab().transform(source.withContent(source.root(), invalid));

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNSUPPORTED);
        assertThat(result.output()).isEqualTo(invalid);
    }

    @Test
    void passesTheInvariants() {
        assertThat(failures(new Retab(), CalibrationSupport.SAMPLE)).isEmpty();
    }
}
