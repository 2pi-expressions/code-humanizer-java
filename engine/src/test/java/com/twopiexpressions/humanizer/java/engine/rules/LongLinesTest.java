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
import java.util.List;
import org.junit.jupiter.api.Test;

class LongLinesTest {

    private static final Configuration NARROW = Texts.BASE.withMaxLineLength(40);

    @Test
    void opensTheOutermostBlockInTheCompactForm() {
        String text = "class T {\n    void m() {\n        go(run(alpha, beta, gamma, del));\n    }\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            "class T {\n    void m() {\n        go(\n            run(alpha, beta, gamma, del)\n        );\n    }\n}\n"
        );
    }

    @Test
    void takesTheExpandedFormWhenTheContentDoesNotFit() {
        String text = "class T {\n    void m() {\n        run(alphabet, betamax, gammaray, deltawing);\n    }\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        run(\n" +
                "            alphabet,\n" +
                "            betamax,\n" +
                "            gammaray,\n" +
                "            deltawing\n" +
                "        );\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void breaksSpansWhenNoBlockIsLeft() {
        String text = "class LongName extends Base implements Runnable {\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo("class LongName extends Base\nimplements Runnable {\n}\n");
    }

    @Test
    void breaksATypeListInTheCompactOrTheExpandedForm() {
        String compact = "class T\nimplements Runnable, Cloneable, Closeable {\n}\n";
        String expanded = "class T\nimplements Runnable, Cloneable, AutoCloseable, Serializable {\n}\n";

        assertThat(repair(compact, NARROW)).isEqualTo("class T\nimplements\n    Runnable, Cloneable, Closeable {\n}\n");
        assertThat(repair(expanded, NARROW)).isEqualTo(
            "class T\nimplements\n    Runnable,\n    Cloneable,\n    AutoCloseable,\n    Serializable {\n}\n"
        );
    }

    @Test
    void movesADeclarationsAnnotationsToTheLineBefore() {
        String text = "class T {\n    @Deprecated @Documented int longerValueName;\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            "class T {\n    @Deprecated @Documented\n    int longerValueName;\n}\n"
        );
    }

    @Test
    void movesAnnotationsToTheLineBeforeBeforeSpreadingTheirArguments() {
        String text = "class T {\n    @SuppressWarnings(\"unchecked\") int value;\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            "class T {\n    @SuppressWarnings(\"unchecked\")\n    int value;\n}\n"
        );
    }

    @Test
    void reportsALineThatCannotBeMadeToFitAndLeavesItUnchanged() {
        String text = "class T {\n    String s = \"a string literal far too long to fit\";\n}\n";

        List<Finding> findings = new Engine(NARROW, LongLines.rules()).check(Texts.model(text));

        assertThat(findings).extracting(Finding::rule, Finding::repairable).containsExactly(
            org.assertj.core.api.Assertions.tuple(LongLines.LENGTH, false)
        );
        assertThat(repair(text, NARROW)).isEqualTo(text);
    }

    @Test
    void improvesAnUnfittableLineWhenAskedTo() {
        String text = "class T {\n    void m() {\n        run(\"a string literal far too long to fit\");\n    }\n}\n";
        Configuration improve = NARROW.withUnfittable(Configuration.Unfittable.IMPROVE);

        assertThat(repair(text, improve)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        run(\n" +
                "            \"a string literal far too long to fit\"\n" +
                "        );\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void bracesASingleStatementBodyBeforeOpeningItsBlocks() {
        String text = "class T {\n    void m() {\n        if (isReady()) run(alphabet, beta); // go\n    }\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        if (isReady()) {\n" +
                "            run(alphabet, beta); // go\n" +
                "        }\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void opensABlockThatHoldsTheWholeStatementFirst() {
        String text = "class T {\n    Runnable r = () -> { if (ready) go(); };\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            "class T {\n    Runnable r = () -> {\n        if (ready) go();\n    };\n}\n"
        );
    }

    @Test
    void opensABlockThatContinuesOnLaterLinesBeforeTheBlocksInsideIt() {
        String text = "class T {\n    void m() { run(alphabet, betamax, gamma);\n        go();\n    }\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            "class T {\n    void m() {\n        run(alphabet, betamax, gamma);\n        go();\n    }\n}\n"
        );
    }

    @Test
    void keepsAnInlineCommentWithTheElementBeforeIt() {
        String text = "class T {\n    void m() {\n        run(alphabet, /* b */ betamax, gammaray);\n    }\n}\n";

        assertThat(repair(text, NARROW)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        run(\n" +
                "            alphabet, /* b */\n" +
                "            betamax,\n" +
                "            gammaray\n" +
                "        );\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void givesTheClosersOfEarlierLinesALineOfTheirOwn() {
        String text = (
            "class T {\n    void m() {\n        go(ready,\n            run(alphabet, betamax, gamma));\n    }\n}\n"
        );

        assertThat(repair(text, NARROW)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        go(ready,\n" +
                "            run(\n" +
                "                alphabet, betamax, gamma\n" +
                "            )\n" +
                "        );\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void movesACommentThatMakesTheLineTooLongToTheLineBefore() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        go(); // the first remark that is long\n" +
            "        run(); // the second remark, also long\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, NARROW)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        // the first remark that is long\n" +
                "        go();\n" +
                "\n" +
                "        // the second remark, also long\n" +
                "        run();\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void movesACommentAfterClosingMarkersBeforeTheLineThatOpenedThem() {
        String text = (
            "class T {\n    void m() {\n        run(() -> {\n        }); // the closing remark, longish\n    }\n}\n"
        );

        assertThat(repair(text, NARROW)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        // the closing remark, longish\n" +
                "        run(() -> {\n" +
                "        });\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void movesACommentAfterAnOpeningMarkerIntoItsBlock() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        run(() -> { // why it runs, longish\n" +
            "            go();\n" +
            "        });\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, NARROW)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        run(() -> {\n" +
                "            // why it runs, longish\n" +
                "            go();\n" +
                "        });\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void exemptsLinesThatCannotBeShortened() {
        String text = (
            "class T {\n" +
            "    /**\n" +
            "     * See https://example.com/a/very/long/address.\n" +
            "     * <pre>\n" +
            "     * a preformatted line that is long\n" +
            "     * </pre>\n" +
            "     */\n" +
            "    // $ ./gradlew build --offline --console=plain\n" +
            "    String s = \"\"\"\n" +
            "        a line of a text block that is long\n" +
            "        \"\"\";\n" +
            "}\n"
        );

        assertThat(new Engine(NARROW, LongLines.rules()).check(Texts.model(text))).isEmpty();
    }

    @Test
    void exemptsPackageAndImportLines() {
        String text = (
            "package com.example.a.very.lengthy.name.that.goes.on;\n" +
            "import com.example.a.very.lengthy.name.with.Type;\n" +
            "class T {\n" +
            "}\n"
        );

        assertThat(new Engine(NARROW, LongLines.rules()).check(Texts.model(text))).isEmpty();
    }

    @Test
    void settlesWithEveryRule() {
        String text = "class T {\n    void m() { if (ready) { run(alphabet, betamax, gammaray, deltawing); } }\n}\n";

        String repaired = new Engine(NARROW, Rules.standard()).repair(Texts.model(text)).model().text();

        assertThat(new Engine(NARROW, Rules.standard()).check(Texts.model(repaired))).extracting(
            Finding::rule
        ).doesNotContain(
            LongLines.LENGTH
        );
    }

    private static String repair(String text, Configuration config) {
        return new Engine(config, LongLines.rules()).repair(Texts.model(text)).model().text();
    }
}
