// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Texts;
import org.junit.jupiter.api.Test;

class BracesTest {

    private static final Engine ENGINE = new Engine(Texts.BASE, Braces.rules());

    @Test
    void bracesTheBodiesOfAMultiLineIf() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        if (a)\n" +
            "            run();\n" +
            "        else\n" +
            "            stop();\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        if (a) {\n" +
                "            run();\n" +
                "        } else {\n" +
                "            stop();\n" +
                "        }\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void leavesOneLineStatementsAndBlocksAlone() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        for (int i = 0; i < n; i++) run();\n" +
            "        while (a) {\n" +
            "            run();\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
    }

    @Test
    void keepsACommentThatTrailsTheBodyOnItsLine() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        while (a)\n" +
            "            run(); // until done\n" +
            "        stop();\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        while (a) {\n" +
                "            run(); // until done\n" +
                "        }\n" +
                "        stop();\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void reportsABodyThatStartsOnItsHeadersLine() {
        String text = "class T {\n    void m() {\n        if (a) run(\n            1);\n    }\n}\n";

        assertThat(ENGINE.check(Texts.model(text))).extracting(Finding::repairable).containsExactly(false);
    }

    @Test
    void letsAContinuationKeywordFollowTheNewBrace() {
        String text = "class T {\n    void m() {\n        if (a)\n            run();\n        else stop();\n    }\n}\n";

        String repaired = Rules.engine(Texts.BASE).repair(Texts.model(text)).model().text();

        assertThat(repaired).isEqualTo(
            "class T {\n    void m() {\n        if (a) {\n            run();\n        } else stop();\n    }\n}\n"
        );
    }

    private static String repair(String text) {
        return ENGINE.repair(Texts.model(text)).model().text();
    }
}
