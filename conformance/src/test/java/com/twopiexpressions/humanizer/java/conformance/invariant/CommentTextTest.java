// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.source.JavaLexer;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CommentTextTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "// foo bar | foo bar",
            "/* foo bar */ | foo bar",
            "/* * foo */ | * foo",
            "//* foo | * foo",
            "/// md text | md text",
            "// /path | /path",
            "/* /path */ | /path",
            "/** doc */ | doc",
            "/** a **/ | a",
            "/* a * */ | a *",
            "/**/ | /",
            "/***/ | ''",
        }
    )
    void removesMarkersOnly(String comment, String words) {
        assertThat(String.join(" ", words(comment))).isEqualTo(words);
    }

    @Test
    void removesLeadingStarsOfContinuationLines() {
        assertThat(words("/**\n * a\n *  b\n */")).containsExactly("a", "b");
        assertThat(words("/* x\n   * y */")).containsExactly("x", "y");
    }

    @Test
    void preservesUnclosedContentAndHandlesEmptyMargins() {
        assertThat(words("/*")).isEmpty();
        assertThat(words("/***\r\n ** first\r\n *\r   second*")).containsExactly("first", "second*");
        assertThat(words("/***\r\n ** first\r\n *\r   second***/")).containsExactly("first", "second");
    }

    @Test
    void rewrappedCommentsHaveTheSameWords() {
        assertThat(words("// one two\n// three")).isEqualTo(words("/* one\n   two three */"));
    }

    @Test
    void collapsesWhitespace() {
        assertThat(CommentText.collapse("  a \n\t b  ")).isEqualTo("a b");
    }

    private static List<String> words(String source) {
        return CommentText.words(JavaLexer.lex(source).comments());
    }
}
