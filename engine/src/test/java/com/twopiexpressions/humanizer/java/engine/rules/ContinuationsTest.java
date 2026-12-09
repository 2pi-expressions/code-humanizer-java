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

class ContinuationsTest {

    private static final Configuration FORBIDDEN = Texts.BASE.withOpeningBraceOwnLine(Configuration.OwnLine.AVOIDED);

    @Test
    void joinsContinuationKeywordsToTheClosingBrace() {
        String text = (
            "class T {\n" +
            "    void m(boolean a) {\n" +
            "        if (a) {\n" +
            "            x();\n" +
            "        }\n" +
            "        else {\n" +
            "            y();\n" +
            "        }\n" +
            "        try {\n" +
            "            x();\n" +
            "        }\n" +
            "        catch (RuntimeException e) {\n" +
            "            y();\n" +
            "        }\n" +
            "        finally {\n" +
            "            z();\n" +
            "        }\n" +
            "        do {\n" +
            "            x();\n" +
            "        }\n" +
            "        while (a);\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, Texts.BASE)).isEqualTo(
            (
                "class T {\n" +
                "    void m(boolean a) {\n" +
                "        if (a) {\n" +
                "            x();\n" +
                "        } else {\n" +
                "            y();\n" +
                "        }\n" +
                "        try {\n" +
                "            x();\n" +
                "        } catch (RuntimeException e) {\n" +
                "            y();\n" +
                "        } finally {\n" +
                "            z();\n" +
                "        }\n" +
                "        do {\n" +
                "            x();\n" +
                "        } while (a);\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void reportsAKeywordAfterAStatementThatIsNotABlockWithoutRepairingIt() {
        String text = "class T {\n    void m(boolean a) {\n        if (a) x();\n        else y();\n    }\n}\n";

        assertThat(findings(text, Texts.BASE)).extracting(Finding::rule, Finding::repairable)
        .containsExactly(org.assertj.core.api.Assertions.tuple(Continuations.KEYWORD, false));
    }

    @Test
    void leavesAKeywordAfterACommentOnItsOwnLineToBeReported() {
        String text = (
            "class T {\n" +
            "    void m(boolean a) {\n" +
            "        if (a) {\n" +
            "            x();\n" +
            "        }\n" +
            "        // otherwise\n" +
            "        else {\n" +
            "            y();\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(findings(text, Texts.BASE)).extracting(Finding::repairable).containsExactly(false);
    }

    @Test
    void allowsOpeningDelimitersOnTheirOwnLineByDefault() {
        String text = "class T\n{\n    void m()\n    {\n    }\n}\n";

        assertThat(findings(text, Texts.BASE)).isEmpty();
    }

    @Test
    void joinsOpeningDelimitersWhenTheyAreForbiddenOnTheirOwnLine() {
        String text = (
            "class T\n{\n    static\n    {\n        int[] a =\n        {\n            1\n        };\n    }\n}\n"
        );

        assertThat(repair(text, FORBIDDEN)).isEqualTo(
            "class T {\n    static {\n        int[] a = {\n            1\n        };\n    }\n}\n"
        );
    }

    @Test
    void placesTheBraceAfterATypeListThatSpansLinesOnItsOwnLine() {
        String text = "class T implements\n    A,\n    B {\n    void m()\n    throws\n        E {\n    }\n}\n";

        assertThat(repair(text, FORBIDDEN)).isEqualTo(
            "class T implements\n    A,\n    B\n{\n    void m()\n    throws\n        E\n    {\n    }\n}\n"
        );
    }

    @Test
    void keepsTheBraceAfterATypeListThatSpansLinesWhereItIs() {
        String text = "class T\nimplements\n    A,\n    B\n{\n}\n";
        String compact = "class T\nimplements A, B {\n}\n";

        assertThat(findings(text, FORBIDDEN)).isEmpty();
        assertThat(findings(compact, FORBIDDEN)).isEmpty();
    }

    private static List<Finding> findings(String text, Configuration config) {
        return new Engine(config, Continuations.rules()).check(Texts.model(text));
    }

    private static String repair(String text, Configuration config) {
        return new Engine(config, Continuations.rules()).repair(Texts.model(text)).model().text();
    }
}
