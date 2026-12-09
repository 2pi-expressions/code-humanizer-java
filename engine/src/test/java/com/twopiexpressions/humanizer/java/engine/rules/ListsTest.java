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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ListsTest {

    private static final Engine ENGINE = new Engine(Texts.BASE, Lists.rules());

    @Test
    void preservesEscapedStatementBoundariesWhileExpandingOrdinaryOnes() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");
        Path example = Path.of("escaped-line-statements/TranslatedLines.java");
        var model = Texts.model(Files.readString(samples.resolve("input").resolve(example)), "TranslatedLines.java");
        String expected = Files.readString(samples.resolve("expected").resolve(example));
        Engine engine = new Engine(Texts.BASE.withMaxLineLength(36), Lists.rules());
        var repair = engine.repair(model);

        assertThat(repair.model().text()).isEqualTo(expected);
        assertThat(repair.remaining()).hasSize(3).allSatisfy(finding -> {
            assertThat(finding.rule()).isEqualTo(Lists.STATEMENT_LINE);
            assertThat(finding.repairable()).isFalse();
        });
    }

    @Test
    void acceptsListsOnOneLineAndListsWithOneElementPerLine() {
        String text = """
            class T {
                void m() {
                    run(1, 2, 3);
                    run(
                        1,
                        2
                    );
                    run(() -> {
                        go();
                    });
                }
            }
            """;

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
    }

    @Test
    void putsEachElementOfAWrappedListOnItsOwnLine() {
        String text = "class T {\n    void m() {\n        run(1, 2,\n            3);\n    }\n}\n";

        assertThat(rules(text)).containsExactly(Lists.ELEMENT_LINE, Lists.ELEMENT_LINE);
        assertThat(repair(text)).isEqualTo(
            "class T {\n    void m() {\n        run(\n            1,\n            2,\n            3);\n    }\n}\n"
        );
    }

    @Test
    void doesNotMixAMultiLineElementWithOthersOnTheOpeningLine() {
        String text = "class T {\n    void m() {\n        run(1, () -> {\n            go();\n        });\n    }\n}\n";

        assertThat(repair(text)).isEqualTo((
            "class T {\n" +
            "    void m() {\n" +
            "        run(\n" +
            "            1,\n" +
            "            () -> {\n" +
            "            go();\n" +
            "        });\n" +
            "    }\n" +
            "}\n"
        ));
    }

    @Test
    void putsEachTypeOfAnImplementsListThatSpansLinesOnItsOwnLine() {
        String text = "class T implements A,\n    B, C {\n}\n";

        assertThat(repair(text)).isEqualTo("class T implements\n    A,\n    B,\n    C {\n}\n");
    }

    @Test
    void putsEachEnumConstantOnItsOwnLineWhenTheyFormSeveralLines() {
        String text = "enum E {\n    A, B,\n    C;\n    int x;\n}\n";

        assertThat(repair(text)).isEqualTo("enum E {\n    A,\n    B,\n    C;\n    int x;\n}\n");
    }

    @Test
    void putsEachResourceOnItsOwnLineWhenTheyFormSeveralLines() {
        String text = (
            "class T {\n" +
            "    void m() throws Exception {\n" +
            "        try (A a = open(); B b = open();\n" +
            "            C c = open()) {\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    void m() throws Exception {\n" +
                "        try (\n" +
                "            A a = open();\n" +
                "            B b = open();\n" +
                "            C c = open()) {\n" +
                "        }\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void expandsAOneLineBodyWhoseStatementSpansLines() {
        String text = "class T {\n    void m() {\n        run(x,\n            () -> { a(); b(); });\n    }\n}\n";

        assertThat(rules(text)).contains(Lists.STATEMENT_LINE);
        assertThat(
            new Engine(Texts.BASE, List.of(Lists.rules().get(0))).repair(Texts.model(text)).model().text()
        ).isEqualTo(
            (
                "class T {\n" +
                "    void m() {\n" +
                "        run(x,\n" +
                "            () -> {\n" +
                "                a();\n" +
                "                b();\n" +
                "            });\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void expandsAOneLineBodyThatDoesNotFit() {
        String text = "class T {\n    void m() { a(); b(); }\n}\n";

        assertThat(
            new Engine(Texts.BASE.withMaxLineLength(20), List.of(Lists.rules().get(0))).repair(
                Texts.model(text)
            ).model().text()
        )
        .isEqualTo("class T {\n    void m() {\n        a();\n        b();\n    }\n}\n");
    }

    @Test
    void movesALeadingCommaToTheEndOfTheLineBefore() {
        String text = "class T {\n    void m() {\n        run(\n            1\n            , 2\n        );\n    }\n}\n";

        assertThat(repair(text)).isEqualTo(
            "class T {\n    void m() {\n        run(\n            1,\n            2\n        );\n    }\n}\n"
        );
    }

    @Test
    void breaksAfterACommentThatFollowsAComma() {
        String text = "class T {\n    void m() {\n        run(1, /* two */ 2,\n            3);\n    }\n}\n";

        assertThat(repair(text)).isEqualTo((
            "class T {\n" +
            "    void m() {\n" +
            "        run(\n" +
            "            1, /* two */\n" +
            "            2,\n" +
            "            3);\n" +
            "    }\n" +
            "}\n"
        ));
    }

    @Test
    void leavesPackedListsPacked() {
        String text = "class T {\n    int[] table = {\n        1, 2, 3, 4,\n        5, 6, 7, 8\n    };\n}\n";

        assertThat(rules(text)).doesNotContain(Lists.ELEMENT_LINE);
    }

    @Test
    void alignsTheNumbersOfAPackedList() {
        String text = (
            "class T {\n" +
            "    double[] table = {\n" +
            "        1, 22, -3.5, 4L,\n" +
            "        100, 2, 3.25, 40L,\n" +
            "        7\n" +
            "    };\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    double[] table = {\n" +
                "          1, 22, -3.5,   4L,\n" +
                "        100,  2,  3.25, 40L,\n" +
                "          7,\n" +
                "    };\n" +
                "}\n"
            )
        );
    }

    @Test
    void alignsHexadecimalDigitsWithoutCountingTypeSuffixes() {
        String source = """
            class T {
                long[] ids = {
                    0xFFL,
                    -0xd,
                    99L,
                };

                double[] scales = {
                    -0X1P3,
                    0x1p2f,
                    12.0f,
                };
            }
            """;

        assertThat(repair(source)).isEqualTo("""
            class T {
                long[] ids = {
                    0xFFL,
                    -0xd,
                      99L,
                };

                double[] scales = {
                    -0X1P3,
                     0x1p2f,
                        12.0f,
                };
            }
            """);
    }

    @Test
    void doesNotAlignAListThatHoldsAComment() {
        String text = (
            "class T {\n    int[] table = {\n        /*0*/ 1, 22, 3, 4,\n        /*1*/ 100, 2, 3, 40\n    };\n}\n"
        );

        assertThat(rules(text)).doesNotContain(Lists.ALIGNMENT);
    }

    @Test
    void doesNotAlignWhenAlignmentIsOff() {
        String text = "class T {\n    int[] table = {\n        1, 22, 3, 4,\n        100, 2, 3, 40\n    };\n}\n";

        assertThat(new Engine(Texts.BASE.withNumericAlignment(false), Lists.rules()).check(Texts.model(text)))
        .extracting(Finding::rule).doesNotContain(Lists.ALIGNMENT);
    }

    @Test
    void alignsTheNumbersOfAListWithOneOnEachLine() {
        String text = """
            class T {
                Object a = List.of(
                    1,
                    10,
                    100
                );

                double[] b = {
                    1.5,
                    10.25,
                    -3,
                };
            }
            """;
        Engine engine = new Engine(Texts.BASE, Rules.standard());

        assertThat(engine.check(Texts.model(text))).extracting(Finding::rule).containsExactly(
            Lists.ALIGNMENT, Lists.ALIGNMENT
        );
        String repaired = engine.repair(Texts.model(text)).model().text();
        assertThat(repaired).isEqualTo("""
            class T {
                Object a = List.of(
                      1,
                     10,
                    100
                );

                double[] b = {
                     1.5,
                    10.25,
                    -3,
                };
            }
            """);
        assertThat(engine.check(Texts.model(repaired))).isEmpty();
        assertThat(
            new Engine(Texts.BASE.withNumericAlignment(false), Rules.standard()).check(Texts.model(text))
        ).isEmpty();
    }

    @Test
    void endsAListWithACommaWhenItsClosingMarkerBeginsItsLine() {
        String text = """
            class T {
                int[] a = {
                    1,
                    2
                };
                int[] b = {
                    1, 2
                };
                int[] c = {1, 2};
                @SuppressWarnings({
                    "a",
                    "b" // last
                })
                int d;
                int[][] e = {{
                    1
                }};
                enum E {
                    A,
                    B
                }
                enum F {
                    A,
                    B;
                    int x;
                }
                enum G {
                    A,
                    B
                    ;
                    int x;
                }
            }
            """;

        assertThat(rules(text)).containsOnly(Lists.TRAILING_COMMA);
        assertThat(repair(text)).isEqualTo("""
            class T {
                int[] a = {
                    1,
                    2,
                };
                int[] b = {
                    1, 2,
                };
                int[] c = {1, 2};
                @SuppressWarnings({
                    "a",
                    "b", // last
                })
                int d;
                int[][] e = {{
                    1,
                }};
                enum E {
                    A,
                    B,
                }
                enum F {
                    A,
                    B;
                    int x;
                }
                enum G {
                    A,
                    B,
                    ;
                    int x;
                }
            }
            """);
    }

    @Test
    void removesTrailingCommasWhenForbiddenAndLeavesThemWhenEitherWill() {
        String text = """
            class T {
                int[] a = {
                    1,
                    2,
                };
                int[] b = {1, 2,};
                enum E {
                    A,
                    B,;
                    int x;
                }
                int[] c = {
                    1
                };
            }
            """;
        Configuration forbidden = Texts.BASE.toBuilder().trailingCommas(Configuration.TrailingCommas.FORBIDDEN).build();
        Configuration any = Texts.BASE.toBuilder().trailingCommas(Configuration.TrailingCommas.ANY).build();

        assertThat(new Engine(forbidden, Lists.rules()).repair(Texts.model(text)).model().text()).isEqualTo("""
            class T {
                int[] a = {
                    1,
                    2
                };
                int[] b = {1, 2};
                enum E {
                    A,
                    B;
                    int x;
                }
                int[] c = {
                    1
                };
            }
            """);
        assertThat(new Engine(any, Lists.rules()).check(Texts.model(text))).isEmpty();
    }

    @Test
    void putsEachStatementOnItsOwnLine() {
        String text = (
            "import a.B; import a.C;\n" +
            "class T {\n" +
            "    void m() {\n" +
            "        x(); y();\n" +
            "        Runnable r = () -> { a(); b(); };\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(rules(text)).containsExactly(Lists.STATEMENT_LINE, Lists.STATEMENT_LINE);
        assertThat(repair(text)).isEqualTo((
            "import a.B;\n" +
            "import a.C;\n" +
            "class T {\n" +
            "    void m() {\n" +
            "        x();\n" +
            "        y();\n" +
            "        Runnable r = () -> { a(); b(); };\n" +
            "    }\n" +
            "}\n"
        ));
    }

    @Test
    void keepsGuardedCaseHeaderAndBodyTogether() {
        String text = """
            class T {
                int m(Object value) {
                    return switch (value) {
                        case Integer i when i > 0 -> 1;
                        default -> 0;
                    };
                }
            }
            """;

        assertThat(rules(text)).isEmpty();
        assertThat(repair(text)).isEqualTo(text);
    }

    @Test
    void splitsAdjacentStatementsWithinAColonCase() {
        String text = """
            class T {
                void m(int value) {
                    switch (value) {
                        case 0:
                            first(); second();
                        default:
                            break;
                    }
                }
            }
            """;

        assertThat(rules(text)).containsExactly(Lists.STATEMENT_LINE);
        assertThat(repair(text)).isEqualTo(text.replace("first(); second();", "first();\n                second();"));
    }

    private static List<String> rules(String text) {
        return ENGINE.check(Texts.model(text)).stream().map(Finding::rule).toList();
    }

    private static String repair(String text) {
        return ENGINE.repair(Texts.model(text)).model().text();
    }
}
