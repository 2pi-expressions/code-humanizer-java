// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class BlocksTest {

    private static final Configuration PARAGRAPH = Texts.BASE;
    private static final Configuration DOUBLE = Texts.BASE.withIndentation(Configuration.Indent.ofSpaces(2), 2);

    @Test
    void findsTheFirstLeadingCommentEvenWhenNoCodePrecedesIt() {
        String note = "/** Documents the first declaration. */";
        var documented = Texts.layout(note + "\nclass T {}\n");
        var bare = Texts.layout("class T {}\n");

        assertThat(Blocks.leadingComment(documented, documented.line(2).first()).text()).isEqualTo(note);
        assertThat(Blocks.leadingComment(bare, bare.line(1).first())).isSameAs(bare.line(1).first());
    }

    @Test
    void acceptsTheParagraphStyle() {
        String text = """
            @Deprecated
            @SuppressWarnings("x")
            public class T
            extends Object
            implements Runnable {
                private final int[] values = {
                    1, 2, 3
                };

                @Override
                public void run() {
                    if (
                        values.length > 0 &&
                        values[0] > 1
                    ) {
                        System.out.println(
                            "many"
                        );
                    } else {
                        switch (values[0]) {
                            case 1:
                                System.out.println("one");
                                break;
                            default:
                                System.out.println("other");
                        }
                    }

                    String joined = String.join(",", "a")
                    .trim()
                    .strip();

                    for (int i = 0; i < 3; i++)
                        System.out.println(i);
                }
            }
            """;

        assertThat(findings(text, PARAGRAPH)).isEmpty();
    }

    @Test
    void acceptsTheDoubleIndentStyle() {
        String text = """
            class T {
              void m(int first, int second) {
                String s = "a"
                    + "b";
                if (
                  first > 0
                  && second > 0
                ) {
                  run(first, second);
                }
              }
            }
            """;

        assertThat(findings(text, DOUBLE)).isEmpty();
    }

    @Test
    void indentsContentOneUnitDeeperThanItsBlock() {
        String text = "class T {\nvoid m() {\n  x();\n    }\n}\n";

        assertThat(repair(text, PARAGRAPH)).isEqualTo("class T {\n    void m() {\n        x();\n    }\n}\n");
    }

    @Test
    void placesAClosingMarkerAtItsOpeningLinesIndentation() {
        String text = "class T {\n    void m() {\n        run(\n            1,\n            2);\n        }\n}\n";

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            "class T {\n    void m() {\n        run(\n            1,\n            2\n        );\n    }\n}\n"
        );
    }

    @Test
    void indentsContinuationLinesByTheConfiguredUnits() {
        String text = "class T {\n    void m() {\n        String s = \"a\"\n                + \"b\";\n    }\n}\n";

        assertThat(rules(text, PARAGRAPH)).contains(Blocks.CONTINUATION);
        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            "class T {\n    void m() {\n        String s = \"a\"\n        + \"b\";\n    }\n}\n"
        );
    }

    @Test
    void setsAMultiLineParagraphApartWithBlankLines() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        x();\n" +
            "        String s = \"a\"\n" +
            "        + \"b\";\n" +
            "        y();\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        x();\n" +
                "\n" +
                "        String s = \"a\"\n" +
                "        + \"b\";\n" +
                "\n" +
                "        y();\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void setsAParagraphThatEndsInATextBlockApartAfterTheTextBlock() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        String s = \"a\"\n" +
            "        + \"\"\"\n" +
            "            b\n" +
            "            \"\"\";\n" +
            "        y();\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        String s = \"a\"\n" +
                "        + \"\"\"\n" +
                "            b\n" +
                "            \"\"\";\n" +
                "\n" +
                "        y();\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void replacesTabsInSpaceIndentation() {
        String text = "class T {\n\tint x;\n}\n";

        assertThat(rules(text, PARAGRAPH)).containsExactly(Blocks.CHARACTERS);
        assertThat(repair(text, PARAGRAPH)).isEqualTo("class T {\n    int x;\n}\n");
    }

    @Test
    void putsCaseLabelsOnTheirOwnLines() {
        String text = (
            "class T {\n" +
            "    void m(int a) {\n" +
            "        switch (a) {\n" +
            "            case 1: break; case 2: break;\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    void m(int a) {\n" +
                "        switch (a) {\n" +
                "            case 1: break;\n" +
                "            case 2: break;\n" +
                "        }\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void reportsBlocksThatDoNotCloseTogether() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        run(map(\n" +
            "            1\n" +
            "        ),\n" +
            "            2\n" +
            "        );\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(rules(text, PARAGRAPH)).contains(Blocks.TOGETHER);
    }

    @Test
    void indentsTheUnitsOfOneContainerAlike() {
        String text = (
            "class T {\n    void m() {\n        run(\n              a,\n                b\n        );\n    }\n}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            "class T {\n    void m() {\n        run(\n              a,\n              b\n        );\n    }\n}\n"
        );
    }

    @Test
    void opensBlocksThatCloseApartOnLinesOfTheirOwn() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        run(map(\n" +
            "            1\n" +
            "        ),\n" +
            "            2\n" +
            "        );\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        run(\n" +
                "            map(\n" +
                "                1\n" +
                "            ),\n" +
                "            2\n" +
                "        );\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void givesTheClosersOfEachOpeningLineALineOfTheirOwn() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        run(a,\n" +
            "            map(\n" +
            "                1\n" +
            "            ));\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        run(\n" +
                "            a,\n" +
                "            map(\n" +
                "                1\n" +
                "            )\n" +
                "        );\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void acceptsTheThreeFormsOfABlocksContent() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        if (a && b) {\n" +
            "        }\n" +
            "        if (\n" +
            "            a && b\n" +
            "        ) {\n" +
            "        }\n" +
            "        if (\n" +
            "            a &&\n" +
            "            b\n" +
            "        ) {\n" +
            "        }\n" +
            "        if (\n" +
            "            a\n" +
            "            && b\n" +
            "        ) {\n" +
            "        }\n" +
            "        if (\n" +
            "            a\n" +
            "            &&\n" +
            "            b\n" +
            "        ) {\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(findings(text, PARAGRAPH)).isEmpty();
    }

    @Test
    void endsTheLineWithTheOpeningMarkerOfContentThatSpansLines() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        if (a\n" +
            "                && b) {\n" +
            "            go();\n" +
            "        }\n" +
            "        run(() -> {\n" +
            "            go();\n" +
            "        });\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        if (\n" +
                "            a\n" +
                "            && b\n" +
                "        ) {\n" +
                "            go();\n" +
                "        }\n" +
                "        run(() -> {\n" +
                "            go();\n" +
                "        });\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void closesBlocksOpenedTogetherWhenOnlyATrailingCommaLiesBetween() {
        String text = (
            "class T {\n" +
            "    int[][] grid = {{\n" +
            "        1\n" +
            "    },\n" +
            "    };\n" +
            "    void m() {\n" +
            "        run(map(\n" +
            "            1\n" +
            "        )\n" +
            "        );\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    int[][] grid = {{\n" +
                "        1\n" +
                "    }};\n" +
                "\n" +
                "    void m() {\n" +
                "        run(map(\n" +
                "            1\n" +
                "        ));\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void settlesAClosingLineOfTwoOpeningLinesWithEveryRule() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        run(a,\n" +
            "            map(\n" +
            "                1\n" +
            "            ));\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(
            new com.twopiexpressions.humanizer.java.engine.Engine(
                PARAGRAPH, com.twopiexpressions.humanizer.java.engine.Rules.standard()
            ).repair(
                Texts.model(text)
            ).model().text()
        )
        .isEqualTo((
            "class T {\n" +
            "    void m() {\n" +
            "        run(\n" +
            "            a,\n" +
            "            map(\n" +
            "                1\n" +
            "            )\n" +
            "        );\n" +
            "    }\n" +
            "}\n"
        ));
    }

    @Test
    void separatesMembersThatSpanLines() {
        String text = (
            "class T {\n" +
            "    int a;\n" +
            "    int b;\n" +
            "    /** Doc. */\n" +
            "    int c;\n" +
            "    void m() {\n" +
            "    }\n" +
            "    int d; // trailing\n" +
            "    // Leading.\n" +
            "    void n() {\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text, PARAGRAPH)).isEqualTo(
            (
                "class T {\n" +
                "    int a;\n" +
                "    int b;\n" +
                "\n" +
                "    /** Doc. */\n" +
                "    int c;\n" +
                "\n" +
                "    void m() {\n" +
                "    }\n" +
                "\n" +
                "    int d; // trailing\n" +
                "\n" +
                "    // Leading.\n" +
                "    void n() {\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void reportsOnlyTheDocumentedEnumConstantsAndMemberThatNeedSeparation() throws IOException {
        Path root = Path.of(System.getProperty("humanizer.repoRoot", ".."));
        String text = Files.readString(root.resolve("samples/input/documented-members/Delivery.java"));

        assertThat(findings(text, PARAGRAPH)).filteredOn(finding -> finding.rule().equals(Blocks.MEMBERS))
        .extracting(finding -> text.substring(finding.start(), finding.end())).containsExactly("@", "LAST", "static");
    }

    @Test
    void leavesTextBlocksAndCommentsInsideThemAlone() {
        String text = (
            "class T {\n    String s = \"\"\"\n  a\n\t\tb\n      \"\"\";\n    /*\n  inner\n     */\n    int x;\n}\n"
        );

        assertThat(findings(text, PARAGRAPH)).extracting(
            com.twopiexpressions.humanizer.java.engine.Finding::rule
        ).containsOnly(
            Blocks.MEMBERS
        );
    }

    @Test
    void movesCommentsWithTheCodeAfterThem() {
        String text = "class T {\n  // note\n  int x;\n}\n";

        assertThat(repair(text, PARAGRAPH)).isEqualTo("class T {\n    // note\n    int x;\n}\n");
    }

    private static List<Finding> findings(String text, Configuration config) {
        return new Engine(config, Blocks.rules()).check(Texts.model(text));
    }

    @Test
    void allowsOneBlankLineInARowUnlessConfiguredOtherwise() {
        String text = "class T {\n    int a;\n\n\n\n    int b;\n\n\n    int c;\n}\n";

        assertThat(repair(text, PARAGRAPH)).isEqualTo("class T {\n    int a;\n\n    int b;\n\n    int c;\n}\n");
        assertThat(repair(text, PARAGRAPH.toBuilder().maxBlankLines(2).build())).isEqualTo(
            "class T {\n    int a;\n\n\n    int b;\n\n\n    int c;\n}\n"
        );
    }

    private static List<String> rules(String text, Configuration config) {
        return findings(text, config).stream().map(Finding::rule).toList();
    }

    private static String repair(String text, Configuration config) {
        return new Engine(config, Blocks.rules()).repair(Texts.model(text)).model().text();
    }

    @Test
    void indentsContentFromTheContinuationLineItsBlockOpensOn() {
        String text = (
            "class T {\n" +
            "    void m() {\n" +
            "        x = first\n" +
            "                + compute(() -> {\n" +
            "            go();\n" +
            "        });\n" +
            "    }\n" +
            "}\n"
        );
        com.twopiexpressions.humanizer.java.engine.Configuration doubled = Texts.BASE.withIndentation(
            Texts.BASE.indent(), 2
        );

        assertThat(
            new com.twopiexpressions.humanizer.java.engine.Engine(doubled, Blocks.rules()).repair(
                Texts.model(text)
            ).model().text()
        )
        .isEqualTo((
            "class T {\n" +
            "    void m() {\n" +
            "        x = first\n" +
            "                + compute(() -> {\n" +
            "                    go();\n" +
            "                });\n" +
            "    }\n" +
            "}\n"
        ));
    }

    @Test
    void indentsAStatementBodyFromTheStatementWhereverItsHeaderWraps() {
        String text = "class T {\n    public static\n            void m() {\n        go();\n    }\n}\n";
        com.twopiexpressions.humanizer.java.engine.Configuration doubled = Texts.BASE.withIndentation(
            Texts.BASE.indent(), 2
        );

        assertThat(
            new com.twopiexpressions.humanizer.java.engine.Engine(doubled, Blocks.rules()).check(Texts.model(text))
        ).isEmpty();
    }

}
