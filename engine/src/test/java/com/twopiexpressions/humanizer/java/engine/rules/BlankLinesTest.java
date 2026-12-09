// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Texts;
import org.junit.jupiter.api.Test;

class BlankLinesTest {

    @Test
    void indentsBlankLinesAsCodeInTheirPlaceWouldBe() {
        String text = "import a.B;\n\nclass T {\n\n    void m() {\n        a();\n\n        b();\n\n    }\n\n}\n";
        Configuration config = Texts.BASE.withBlankLines(Configuration.BlankLines.INDENTED);

        assertThat(new Engine(config, Blocks.rules()).repair(Texts.model(text)).model().text())
        .isEqualTo((
            "import a.B;\n" +
            "\n" +
            "class T {\n" +
            "    \n" +
            "    void m() {\n" +
            "        a();\n" +
            "        \n" +
            "        b();\n" +
            "        \n" +
            "    }\n" +
            "    \n" +
            "}\n"
        ));
    }

    @Test
    void emptiesBlankLinesWhenConfigured() {
        String text = "class T {\n    void m() {\n        a();\n        \n        b();\n    }\n}\n";

        assertThat(new Engine(Texts.BASE, Blocks.rules()).repair(Texts.model(text)).model().text())
        .isEqualTo("class T {\n    void m() {\n        a();\n\n        b();\n    }\n}\n");
    }

    @Test
    void leavesTheBlankLinesOfTextBlocksAndCommentsAlone() {
        String text = (
            "class T {\n    String s = \"\"\"\n        a\n\n        b\n        \"\"\";\n    /*\n\n     */\n}\n"
        );

        assertThat(
            new Engine(Texts.BASE.withBlankLines(Configuration.BlankLines.INDENTED), Blocks.rules()).check(
                Texts.model(text)
            )
        ).isEmpty();
    }
}
