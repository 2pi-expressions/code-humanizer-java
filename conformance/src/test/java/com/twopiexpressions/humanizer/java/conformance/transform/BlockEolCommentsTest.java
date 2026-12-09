// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.apply;
import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.failures;
import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.unit;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BlockEolCommentsTest {

    @Test
    void turnsEndOfLineCommentsIntoBlockComments() {
        String input = "class T {\n    int a; // one\n    // own line\n    int b; //* star\n    int c; /// md\n}\n";
        String output = (
            "class T {\n    int a; /* one */\n    // own line\n    int b; /* * star */\n    int c; /// md\n}\n"
        );

        assertThat(apply(new BlockEolComments(), input)).isEqualTo(output);
    }

    @Test
    void skipsCommentsContainingACommentEndOrUnicodeEscape() {
        String input = "class T {\n    int a; // a */ b\n    int b; // \\u0041\n}\n";

        assertThat(apply(new BlockEolComments(), input)).isEqualTo(input);
    }

    @Test
    void leavesUnparseableInputForAnotherTransform() {
        var source = unit("class T {\n    int a = ; // unfinished\n}\n");
        var result = new BlockEolComments().transform(source);

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNSUPPORTED);
        assertThat(result.output()).isEqualTo(source.bytes());
    }

    @Test
    void passesTheInvariants() {
        assertThat(failures(new BlockEolComments(), CalibrationSupport.SAMPLE)).isEmpty();
    }
}
