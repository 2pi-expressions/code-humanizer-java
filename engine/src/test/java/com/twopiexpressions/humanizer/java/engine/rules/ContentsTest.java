// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Texts;
import org.junit.jupiter.api.Test;

class ContentsTest {

    private static final Engine ENGINE = new Engine(Texts.BASE, Contents.rules());

    @Test
    void reportsEmptyBlocksExceptMethodAndConstructorBodies() {
        String text = """
            class T {
                T() {}
                void m() {}
                void n() {
                    try {
                        run();
                    } catch (RuntimeException e) {
                    }
                    Runnable r = () -> {};
                    if (ready) {
                        // Nothing to do yet.
                    }
                }
                static {
                }
            }
            """;

        assertThat(ENGINE.check(Texts.model(text))).extracting(Finding::rule, Finding::line).containsExactly(
            tuple(Contents.EMPTY_BLOCK, 7),
            tuple(Contents.EMPTY_BLOCK, 9),
            tuple(Contents.EMPTY_BLOCK, 14)
        );
    }

    @Test
    void acceptsEmptyMethodAndConstructorBodiesUnlessConfigured() {
        String text = "class T {\n    T() {}\n    void m() {}\n}\n";
        com.twopiexpressions.humanizer.java.engine.Configuration strict = (
            Texts.BASE.toBuilder()
            .emptyMethodBodies(com.twopiexpressions.humanizer.java.engine.Configuration.EmptyBody.COMMENTED)
            .emptyConstructorBodies(com.twopiexpressions.humanizer.java.engine.Configuration.EmptyBody.COMMENTED)
            .build()
        );

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
        assertThat(new Engine(strict, Contents.rules()).check(Texts.model(text))).extracting(
            Finding::line
        ).containsExactly(
            2, 3
        );
    }

    @Test
    void writesAnUpperCaseLongSuffix() {
        String text = "class T {\n    long a = 10l, b = 0xFFl, c = 3L;\n}\n";

        assertThat(repair(text)).isEqualTo("class T {\n    long a = 10L, b = 0xFFL, c = 3L;\n}\n");
    }

    @Test
    void removesStraySemicolons() {
        String text = (
            "import a.B;\n" +
            "class T {\n" +
            "    ;\n" +
            "    ;;\n" +
            "    int x;;\n" +
            "    void m() {\n" +
            "        run();;\n" +
            "        while (next());\n" +
            "    }\n" +
            "};\n"
        );

        assertThat(repair(text)).isEqualTo(
            "import a.B;\nclass T {\n    int x;\n    void m() {\n        run();\n        while (next());\n    }\n}\n"
        );
    }

    @Test
    void enforcesTheFinalNewlineAsConfigured() {
        com.twopiexpressions.humanizer.java.engine.Configuration forced = (
            Texts.BASE.toBuilder()
            .finalNewline(com.twopiexpressions.humanizer.java.engine.Configuration.FinalNewline.FORCED).build()
        );
        com.twopiexpressions.humanizer.java.engine.Configuration prohibited = (
            Texts.BASE.toBuilder()
            .finalNewline(com.twopiexpressions.humanizer.java.engine.Configuration.FinalNewline.PROHIBITED).build()
        );

        assertThat(new Engine(forced, Contents.rules()).repair(Texts.model("class T {\n}")).model().text()).isEqualTo(
            "class T {\n}\n"
        );
        assertThat(
            new Engine(prohibited, Contents.rules()).repair(Texts.model("class T {\n}\n")).model().text()
        ).isEqualTo(
            "class T {\n}"
        );
        assertThat(ENGINE.check(Texts.model("class T {\n}"))).isEmpty();
    }

    @Test
    void reportsControlCharactersWrittenAsThemselves() {
        String text = (
            "class T {\n" +
            "    String a = \"one\ttwo\";\n" +
            "    char b = '\t';\n" +
            "    String c = \"one\\ttwo\";\n" +
            "    String d = \"\"\"\n" +
            "        one\ttwo\n" +
            "        \"\"\";\n" +
            "}\n"
        );

        assertThat(ENGINE.check(Texts.model(text))).extracting(Finding::rule, Finding::line).containsExactly(
            tuple(Contents.CONTROL_CHARACTER, 2),
            tuple(Contents.CONTROL_CHARACTER, 3)
        );
    }

    private static String repair(String text) {
        return ENGINE.repair(Texts.model(text)).model().text();
    }
}
