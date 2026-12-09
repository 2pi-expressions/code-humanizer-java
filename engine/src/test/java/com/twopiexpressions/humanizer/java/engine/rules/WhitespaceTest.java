// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.util.List;
import org.junit.jupiter.api.Test;

class WhitespaceTest {

    private static final Engine ENGINE = new Engine(Texts.BASE, Whitespace.rules());

    @Test
    void acceptsConventionalSpacing() {
        String text = """
            @SuppressWarnings("unchecked")
            class T<K, V extends Comparable<V> & java.io.Serializable> {
                int[] values = {1, 2, 3};
                java.util.function.IntUnaryOperator f = x -> -x + 1;

                int m(int a, String... rest) throws Exception {
                    for (int i = 0; i < a; i++) {
                        a += i > 2 ? i : -i;
                    }
                    for (;;) {
                        break;
                    }
                    label:
                    while (!rest[0].isEmpty()) {
                        a--;
                    }
                    switch (a) {
                        case 1 -> a = 2;
                        default -> { a = 3; }
                    }
                    try {
                        return java.util.List.<String>of().size();
                    } catch (IllegalStateException | IllegalArgumentException e) {
                        return a;
                    } finally {
                        java.util.Objects.requireNonNull(String::valueOf);
                    }
                }
            }
            """;

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
    }

    @Test
    void requiresSpacesAfterCommasAndAroundOperators() {
        String text = "class T {\n    int m(int a,int b) {\n        return a+b>1?a:b;\n    }\n}\n";

        assertThat(rules(text)).containsExactly(
            Whitespace.REQUIRED,
            Whitespace.REQUIRED,
            Whitespace.REQUIRED,
            Whitespace.REQUIRED,
            Whitespace.REQUIRED,
            Whitespace.REQUIRED,
            Whitespace.REQUIRED,
            Whitespace.REQUIRED,
            Whitespace.REQUIRED
        );
        assertThat(repair(text)).isEqualTo(
            "class T {\n    int m(int a, int b) {\n        return a + b > 1 ? a : b;\n    }\n}\n"
        );
    }

    @Test
    void requiresSpacesAroundKeywordsAndBodies() {
        String text = "class T{\n    void m(boolean a) {\n        if(a){x();}else{y();}\n    }\n}\n";

        assertThat(repair(text)).isEqualTo(
            "class T {\n    void m(boolean a) {\n        if (a) { x(); } else { y(); }\n    }\n}\n"
        );
    }

    @Test
    void forbidsSpacesAroundDotsAndBeforeBrackets() {
        String text = (
            "class T {\n" +
            "    int m(int [] a) {\n" +
            "        return a . length + java.util.List . of() . size () ;\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            "class T {\n    int m(int[] a) {\n        return a.length + java.util.List.of().size();\n    }\n}\n"
        );
    }

    @Test
    void acceptsSpacesJustInsideBrackets() {
        String text = (
            "class T {\n    int m( int[] a ) {\n        return a[ 0 ] + java.util.List.of( 1, 2 ).size();\n    }\n}\n"
        );

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
    }

    @Test
    void forbidsSpacesAroundUnaryOperatorsAndBeforeSeparators() {
        String text = (
            "class T {\n" +
            "    void m(int a , boolean b) {\n" +
            "        a ++ ;\n" +
            "        b = ! b;\n" +
            "        int c = - x;\n" +
            "        int d = - 1;\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo((
            "class T {\n" +
            "    void m(int a, boolean b) {\n" +
            "        a++;\n" +
            "        b = !b;\n" +
            "        int c = -x;\n" +
            "        int d = - 1;\n" +
            "    }\n" +
            "}\n"
        ));
    }

    @Test
    void forbidsSpacesAfterAtAndBeforeLabelColons() {
        String text = (
            "class T {\n" +
            "    @ Deprecated\n" +
            "    void m(int a) {\n" +
            "        outer :\n" +
            "        switch (a) {\n" +
            "            case 1 :\n" +
            "                break;\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo((
            "class T {\n" +
            "    @Deprecated\n" +
            "    void m(int a) {\n" +
            "        outer:\n" +
            "        switch (a) {\n" +
            "            case 1:\n" +
            "                break;\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        ));
    }

    @Test
    void removesTrailingWhitespaceOutsideCommentsAndTextBlocks() {
        String text = (
            "class T {  \n    /** Doc. \t\n     */\n    String s = \"\"\"\n        a  \n        \"\"\";\t\n}\n"
        );

        assertThat(rules(text)).containsExactly(Whitespace.TRAILING, Whitespace.TRAILING);
        assertThat(repair(text)).isEqualTo(
            "class T {\n    /** Doc. \t\n     */\n    String s = \"\"\"\n        a  \n        \"\"\";\n}\n"
        );
    }

    @Test
    void leavesPairsWithCommentsBetweenThemAlone() {
        String text = "class T {\n    int m(int a /* first */ ,int b) {\n        return a/* x */+b;\n    }\n}\n";

        assertThat(rules(text)).containsExactly(Whitespace.REQUIRED, Whitespace.REQUIRED);
    }

    @Test
    void preservesACarriageReturnInsideACommentBetweenTokens() {
        String input = "class T {\r    int value = 1/* keep\r   here */+2;\r}\r";
        String expected = "class T {\r    int value = 1/* keep\r   here */+ 2;\r}\r";

        assertThat(repair(input)).isEqualTo(expected);
        assertThat(repair(expected)).isEqualTo(expected);
    }

    @Test
    void neverAddsOrRemovesLineBreaks() {
        String text = "class T {\n    int m(int a,\n        int b) {\n        return a\n            + b;\n    }\n}\n";

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
    }

    @Test
    void keepsTheBracesOfADoubleBraceInitializerTogether() {
        String text = (
            "class T {\n    Object list = new java.util.ArrayList<String>() { {\n        add(\"a\");\n    } };\n}\n"
        );

        assertThat(repair(text)).isEqualTo(
            "class T {\n    Object list = new java.util.ArrayList<String>() {{\n        add(\"a\");\n    }};\n}\n"
        );
    }

    @Test
    void separatesTheSlashesOfALineCommentFromCodeAndText() {
        String text = (
            "class T {\n" +
            "    int a;// note\n" +
            "    //note\n" +
            "    //\n" +
            "    ////////\n" +
            "    String s = \"\";//$NON-NLS-1$\n" +
            "    //noinspection unused\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    int a; // note\n" +
                "    // note\n" +
                "    //\n" +
                "    ////////\n" +
                "    String s = \"\"; //$NON-NLS-1$\n" +
                "    //noinspection unused\n" +
                "}\n"
            )
        );
    }

    private static List<String> rules(String text) {
        return ENGINE.check(Texts.model(text)).stream().map(Finding::rule).toList();
    }

    private static String repair(String text) {
        return ENGINE.repair(Texts.model(text)).model().text();
    }
}
