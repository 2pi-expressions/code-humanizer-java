// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Configuration.Spacing;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpacingTest {

    private static final Configuration DEFAULTS = Configuration.defaults().withMaxLineLength(120);

    @Test
    void explicitFormattingLeavesAlignmentBetweenNonOperators() {
        String source = "class T { int     count   = 2   +   3; }";
        String expected = "class T { int     count = 2 + 3; }";
        var engine = new Engine(DEFAULTS, List.of(Whitespace.formattingRule()));

        assertThat(engine.repair(Texts.model(source)).model().text()).isEqualTo(expected);
        assertThat(engine.check(Texts.model(expected))).isEmpty();
    }

    @Test
    void spacesTheInsideOfBracesButNotOfParenthesesOrBracketsByDefault() {
        String text = (
            "class T {\n" +
            "    int[] a = {1, 2};\n" +
            "    int[] b = {};\n" +
            "    java.util.List< String > c;\n" +
            "    void m( int x ) {\n" +
            "        if ( x > 0 ) run( a[ x ], ( x + 1 ), ( long )x );\n" +
            "        Runnable r = () -> {run();};\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(DEFAULTS, text)).isEqualTo(
            (
                "class T {\n" +
                "    int[] a = { 1, 2 };\n" +
                "    int[] b = {};\n" +
                "    java.util.List<String> c;\n" +
                "    void m(int x) {\n" +
                "        if (x > 0) run(a[x], (x + 1), (long) x);\n" +
                "        Runnable r = () -> { run(); };\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void keepsBracesOfTheSameKindTogether() {
        String text = (
            "class T {\n" +
            "    int[][] grid = { { 1, 2 }, { 3, 4 } };\n" +
            "    Object list = new java.util.ArrayList<String>() { {\n" +
            "        add(\"a\");\n" +
            "    } };\n" +
            "    class Inner { void m() { run(); } }\n" +
            "}\n"
        );

        assertThat(repair(DEFAULTS, text)).isEqualTo(
            (
                "class T {\n" +
                "    int[][] grid = {{ 1, 2 }, { 3, 4 }};\n" +
                "    Object list = new java.util.ArrayList<String>() {{\n" +
                "        add(\"a\");\n" +
                "    }};\n" +
                "    class Inner { void m() { run(); }}\n" +
                "}\n"
            )
        );
    }

    @Test
    void spacesAroundVarargs() {
        String text = "class T {\n    void m(Object o, String ...rest) {\n    }\n}\n";

        assertThat(repair(DEFAULTS, text)).isEqualTo("class T {\n    void m(Object o, String... rest) {\n    }\n}\n");
    }

    @Test
    void writesTheSpacesThatTheConfigurationRequires() {
        Configuration spaced = DEFAULTS.withSpaces(new Configuration.Spaces(
            Spacing.REQUIRED,
            Spacing.REQUIRED,
            Spacing.REQUIRED,
            Spacing.REQUIRED,
            Spacing.REQUIRED,
            Spacing.REQUIRED,
            Spacing.REQUIRED,
            Spacing.REQUIRED,
            Spacing.REQUIRED
        ));
        String text = "class T {\n    @A(1)\n    void m(int x) { run((long)x, a[x], (x)); }\n}\n";

        assertThat(repair(spaced, text)).isEqualTo(
            "class T {\n    @A( 1 )\n    void m( int x ) { run( ( long ) x, a[ x ], ( x ) ); }\n}\n"
        );
    }

    @Test
    void removesTheSpacesThatTheConfigurationForbids() {
        Configuration tight = DEFAULTS.withSpaces(new Configuration.Spaces(
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN,
            Spacing.FORBIDDEN
        ));
        String text = "class T {\n    int[] a = { 1, 2 };\n    @A( 1 )\n    void m( int x ) { run( (long) x ); }\n}\n";

        assertThat(repair(tight, text)).isEqualTo(
            "class T {\n    int[] a = {1, 2};\n    @A(1)\n    void m(int x) {run((long)x);}\n}\n"
        );
    }

    @Test
    void acceptsEitherWhereTheConfigurationAcceptsAnything() {
        String text = (
            "class T {\n    int[] a = { 1, 2 }, b = {3};\n    void m() { run( 1 ); run(2); long x = (long)3; }\n}\n"
        );

        assertThat(
            new Engine(DEFAULTS.withSpaces(Configuration.Spaces.unjudged()), Whitespace.rules()).check(
                Texts.model(text)
            )
        ).isEmpty();
    }

    @Test
    void settlesAStraySemicolonAfterABraceAndACommaBeforeOne() {
        String text = "class T { ;\n    enum E { A, B, ; }\n}\n";

        assertThat(new Engine(DEFAULTS, Whitespace.rules()).repair(Texts.model(text)).model().text())
        .isEqualTo("class T { ;\n    enum E { A, B,; }\n}\n");
    }

    private static String repair(Configuration config, String text) {
        return new Engine(config, Whitespace.rules()).repair(Texts.model(text)).model().text();
    }
}
