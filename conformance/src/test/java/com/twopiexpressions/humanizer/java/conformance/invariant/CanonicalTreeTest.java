// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import org.junit.jupiter.api.Test;

class CanonicalTreeTest {

    @Test
    void ignoresLayoutAndComments() {
        assertSame(
            "class T { void m() { if (a) { b(); } } }",
            (
                "class T\n" +
                "{\n" +
                "    // note\n" +
                "    void m()\n" +
                "    {\n" +
                "        if (\n" +
                "            a\n" +
                "        ) { /* x */ b(); }\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void treatsInsertedBracesAsNoChange() {
        assertSame(
            (
                "class T { void m() { if (a) b(); else if (c) d(); else e(); for (;;) f(); for (int i : is) g();" +
                " while (h) i(); do j(); while (k); } }"
            ),
            (
                "class T { void m() { if (a) { b(); } else { if (c) { d(); } else { e(); } } for (;;) { f(); } for" +
                " (int i : is) { g(); } while (h) { i(); } do { j(); } while (k); } }"
            )
        );
    }

    @Test
    void treatsParenthesesThatKeepTheGroupingAsNoChange() {
        assertSame(
            "class T { int a = b + c; int m() { return a + b * c || d; } Runnable r() { return () -> { return; }; } }",
            (
                "class T { int a = (\n" +
                "    b + c\n" +
                "); int m() { return (a + (b * c)) || d; } Runnable r() { return (() -> { return; }); } }"
            )
        );
        assertDifferent("class T { int m() { return (a + b) * c; } }", "class T { int m() { return a + b * c; } }");
    }

    @Test
    void detectsEveryRegroupingOfAnExpression() {
        String[][] regrouped = {
            { "(a + b) * c", "a + b * c" },
            { "a * (b + c)", "a * b + c" },
            { "a - (b - c)", "a - b - c" },
            { "(a - b) - c", "a - (b - c)" },
            { "a / (b * c)", "a / b * c" },
            { "(a || b) && c", "a || b && c" },
            { "a && (b || c)", "a && b || c" },
            { "(a | b) & c", "a | b & c" },
            { "(a << b) + c", "a << b + c" },
            { "(x ? a : b) + c", "x ? a : b + c" },
            { "x ? (a ? b : c) : d", "(x ? a : b) ? c : d" },
            { "-(a + b)", "-a + b" },
            { "!(a && b)", "!a && b" },
            { "(int) (a + b)", "(int) a + b" },
            { "(a + b).hashCode()", "a + b.hashCode()" },
            { "(a == b) == c", "a == (b == c)" },
            { "\"s\" + (a + b)", "\"s\" + a + b" },
        };
        for (String[] pair : regrouped) {
            assertDifferent("class T { Object v = " + pair[0] + "; }", "class T { Object v = " + pair[1] + "; }");
        }
    }

    @Test
    void acceptsParenthesesThatMatchThePrecedence() {
        String[][] same = {
            { "a + (b * c)", "a + b * c" },
            { "(a * b) + c", "a * b + c" },
            { "(a - b) - c", "a - b - c" },
            { "(a && b) || c", "a && b || c" },
            { "((a))", "a" },
            { "(x ? a : b)", "x ? a : b" },
            { "(\n    a\n    && b\n)", "a && b" },
        };
        for (String[] pair : same) {
            assertSame("class T { Object v = " + pair[0] + "; }", "class T { Object v = " + pair[1] + "; }");
        }
    }

    @Test
    void detectsAnElseMovedToAnotherIf() {
        assertDifferent(
            "class T { void m() { if (a) if (b) x(); else y(); } }",
            "class T { void m() { if (a) { if (b) x(); } else y(); } }"
        );
    }

    @Test
    void detectsRenamesOperatorsAndModifiers() {
        assertDifferent("class T { int a = 1; }", "class T { int b = 1; }");
        assertDifferent("class T { int a = 1 + 2; }", "class T { int a = 1 - 2; }");
        assertDifferent("class T { int a; }", "class T { public int a; }");
    }

    @Test
    void comparesLiteralsBySpelling() {
        assertDifferent("class T { int a = 0x10; }", "class T { int a = 16; }");
        assertDifferent("class T { char c = '\\t'; }", "class T { char c = '\t'; }");
    }

    @Test
    void keepsConcatenatedStringLiteralsSeparate() {
        assertSame("class T { String s = \"a\" + \"b\"; }", "class T { String s = \"a\" // note\n    + \"b\"; }");
        assertDifferent("class T { String s = \"a\" + \"b\"; }", "class T { String s = \"ab\"; }");
    }

    @Test
    void comparesTextBlocksByValue() {
        assertSame(
            "class T { String s = \"\"\"\n        a\n          b\n        \"\"\"; }",
            "class T { String s = \"\"\"\n    a\n      b\n    \"\"\"; }"
        );
        assertDifferent(
            "class T { String s = \"\"\"\n    a\n      b\n    \"\"\"; }",
            "class T { String s = \"\"\"\n    a\n     b\n    \"\"\"; }"
        );
    }

    @Test
    void readsALowerCaseLongSuffixAsTheUpperCaseOne() {
        assertSame("class T { long a = 1L; }", "class T { long a = 1l; }");
        assertDifferent("class T { long a = 1L; }", "class T { long a = 2L; }");
    }

    @Test
    void distinguishesStaticAndModuleImportsAndKeepsTheirOrderIrrelevant() {
        assertSame(
            "import static java.lang.Math.max;\nimport module java.base;\nimport java.util.List;\nclass T {}",
            "import java.util.List;\nimport module java.base;\nimport static java.lang.Math.max;\nclass T {}"
        );
        assertDifferent("import static java.lang.Math.max;\nclass T {}", "import java.lang.Math.max;\nclass T {}");
        assertDifferent("import module java.base;\nclass T {}", "import java.base.*;\nclass T {}");
    }

    @Test
    void comparesTheModifiersOfAModuleDirective() {
        String module = "module m {\n    requires static a;\n    requires transitive b;\n}\n";

        assertThat(canonical(module, "module-info.java")).isEqualTo(
            canonical(module.replace("\n    ", " "), "module-info.java")
        );
        assertThat(canonical(module, "module-info.java")).isNotEqualTo(
            canonical(module.replace("static a", "a"), "module-info.java")
        );
        assertThat(canonical(module, "module-info.java")).isNotEqualTo(
            canonical(module.replace("transitive b", "b"), "module-info.java")
        );
    }

    private static void assertSame(String a, String b) {
        assertThat(canonical(b)).isEqualTo(canonical(a));
    }

    private static void assertDifferent(String a, String b) {
        assertThat(canonical(b)).isNotEqualTo(canonical(a));
    }

    private static String canonical(String source) {
        return canonical(source, "T.java");
    }

    private static String canonical(String source, String fileName) {
        ParsedSource parsed = Javac.parse(source, 25, fileName);
        assertThat(parsed.errors()).isEmpty();
        return CanonicalTree.of(parsed);
    }
}
