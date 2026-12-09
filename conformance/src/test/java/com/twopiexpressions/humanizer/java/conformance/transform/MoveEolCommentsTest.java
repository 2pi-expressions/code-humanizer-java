// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.apply;
import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.failures;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MoveEolCommentsTest {

    @Test
    void movesEndOfLineCommentsAboveTheirLine() {
        assertThat(apply(new MoveEolComments(), "class T {\n    int a = 1; // one\n    int b; // two\n}\n"))
        .isEqualTo("class T {\n    // one\n    int a = 1;\n    // two\n    int b;\n}\n");
    }

    @Test
    void usesTheLineEndingOfTheLine() {
        assertThat(apply(new MoveEolComments(), "class T {\r\n    int a; // one\r\n}"))
        .isEqualTo("class T {\r\n    // one\r\n    int a;\r\n}");
    }

    @Test
    void leavesOwnLineCommentsAndTextBlocksAlone() {
        String input = "class T {\n    // own\n    String s = \"\"\"\n        x // y\n        \"\"\";\n}\n";

        assertThat(apply(new MoveEolComments(), input)).isEqualTo(input);
    }

    @Test
    void leavesLinesThatContinueABlockCommentOrATextBlock() {
        String block = "class T {\n    /* a\n       b */ int x; // c\n}\n";
        String text = "class T {\n    String s = \"\"\"\n        x\n        \"\"\"; // c\n}\n";

        assertThat(apply(new MoveEolComments(), block)).isEqualTo(block);
        assertThat(apply(new MoveEolComments(), text)).isEqualTo(text);
    }

    @Test
    void removesTabsBeforeTheCommentAndUsesTheLineEndingBeforeAnUnterminatedLastLine() {
        assertThat(apply(new MoveEolComments(), "class T {\n    int a;\t// c\n}\n"))
        .isEqualTo("class T {\n    // c\n    int a;\n}\n");

        assertThat(apply(new MoveEolComments(), "class T {}\r\nclass U {} // c"))
        .isEqualTo("class T {}\r\n// c\r\nclass U {}");

        assertThat(apply(new MoveEolComments(), "class T {} // c")).isEqualTo("class T {} // c");
    }

    @Test
    void declinesASourceJavacCannotParse() {
        TransformResult result = new MoveEolComments().transform(CalibrationSupport.unit("class T { // c"));

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNSUPPORTED);
    }

    @Test
    void passesTheInvariants() {
        assertThat(failures(new MoveEolComments(), CalibrationSupport.SAMPLE)).isEmpty();
    }
}
