// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tells commented-out Java from prose, through the structural signals and through javac.
 */
class CommentedCodeTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "int count = compute(first, second);\n",
        "if (ready) {\n",
        "}\n",
        "import java.util.List\n",
        "return value + 1;\n",
        "public static void main(String[] arguments)\n",
        "@Override\n",
        "record Point(int x, int y) {}\n",
        "values.add(next)\n",
        "x = y + z\n",
    })
    void recognizesCodeByItsShapeOrBecauseJavacParsesIt(String text) {
        assertThat(CommentedCode.is(text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "A translated newline is not a physical line break.\n",
        "Returns the value (or the fallback) when the key is absent.\n",
        "See the cache, which keeps at most a hundred entries = enough.\n",
        "Call markup first, then\nreturn to the caller with its answer.\n",
    })
    void keepsProseThatMentionsCodeAsProse(String text) {
        assertThat(CommentedCode.is(text)).isFalse();
        assertThat(CommentedCode.is(text)).as("the cached verdict").isFalse();
    }

    @Test
    void keepsGivingVerdictsAfterItForgetsTheOldest() {
        for (int i = 0; i <= CommentedCode.REMEMBERED; i++) {
            assertThat(CommentedCode.is("class Remembered" + i + " {}\n")).isTrue();
        }
        assertThat(CommentedCode.is("class Remembered0 {}\n")).isTrue();
    }
}
