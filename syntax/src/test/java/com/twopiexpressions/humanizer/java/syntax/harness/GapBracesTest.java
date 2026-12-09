// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.invariant.Invariants;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.transform.Application;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult.LineRange;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class GapBracesTest {

    private static final String IF_ELSE = """
        class T {
            void m(boolean ready) {
                if (ready) // why
                    start(); // trailing
                else
                    pause(1);
                next();
            }
        }
        """;

    private static final String NOT_ALL_REPAIRABLE = """
        class T {
            void m(boolean a, int x) {
                if (a)
                    call(2);
                // otherwise
                else
                    call(3);
                for (int i = 0; i < x; i++)
                    if (i > 1)
                        call(i); // c
                done();
            }
        }
        """;

    @Test
    void bracesAnIfAndElseAndJoinsTheElse() {
        assertRepaired(IF_ELSE, """
            class T {
                void m(boolean ready) {
                    if (ready) { // why
                        start(); // trailing
                    } else {
                        pause(1);
                    }
                    next();
                }
            }
            """);
    }

    @Test
    void movesACommentTrailingTheBodyIntoTheBlock() {
        assertRepaired(
            """
            class T {
                void m() {
                    for (int i = 0; i < 3; i++)
                        step(); // each
                    done();
                }
            }
            """, """
            class T {
                void m() {
                    for (int i = 0; i < 3; i++) {
                        step(); // each
                    }
                    done();
                }
            }
            """
        );
    }

    @Test
    void movesACommentTrailingTheLastStatementOfABlock() {
        assertRepaired(
            """
            class T {
                void m(boolean a) {
                    if (a)
                        x(); // c
                }
            }
            """, """
            class T {
                void m(boolean a) {
                    if (a) {
                        x(); // c
                    }
                }
            }
            """
        );
    }

    @Test
    void placesTheWhileOfADoAfterTheBrace() {
        assertRepaired(
            """
            class T {
                void m(int x) {
                    do
                        x++;
                    while (x < 3);
                }
            }
            """, """
            class T {
                void m(int x) {
                    do {
                        x++;
                    } while (x < 3);
                }
            }
            """
        );
    }

    @Test
    void movesAnElseFromTheBodysLine() {
        assertRepaired(
            """
            class T {
                void m(boolean a) {
                    if (a)
                        x(); else
                        y();
                }
            }
            """, """
            class T {
                void m(boolean a) {
                    if (a) {
                        x();
                    } else {
                        y();
                    }
                }
            }
            """
        );
    }

    @Test
    void keepsCrlfLineEndings() {
        assertRepaired(
            "class T {\r\n    void m(int x) {\r\n        while (x > 0)\r\n            x--;\r\n    }\r\n}\r\n",
            (
                "class T {\r\n" +
                "    void m(int x) {\r\n" +
                "        while (x > 0) {\r\n" +
                "            x--;\r\n" +
                "        }\r\n" +
                "    }\r\n" +
                "}\r\n"
            )
        );
    }

    @Test
    void leavesWhatItCannotRepairAndBracesTheRest() {
        // The inner if becomes repairable once the loop's braces put it directly in a block; a second pass braces it.
        assertRepaired(NOT_ALL_REPAIRABLE, """
            class T {
                void m(boolean a, int x) {
                    if (a)
                        call(2);
                    // otherwise
                    else {
                        call(3);
                    }
                    for (int i = 0; i < x; i++) {
                        if (i > 1) {
                            call(i); // c
                        }
                    }
                    done();
                }
            }
            """);
    }

    @Test
    void reportsTheLinesItChanged() {
        TransformResult result = new GapBraces().transform(HarnessSupport.unit("T.java", IF_ELSE));

        assertThat(result.regions()).contains(List.of(new LineRange(3, 6)));
        assertThat(result.repairedRules()).containsExactly("multiline-body-braces");
    }

    @Test
    void satisfiesTheInvariants() {
        for (String sample : List.of(IF_ELSE, NOT_ALL_REPAIRABLE)) {
            SourceUnit unit = HarnessSupport.unit("T.java", sample);
            Application first = Application.of(new GapBraces(), unit);
            SourceUnit output = unit.withContent(Path.of("unused"), first.result().output());
            Application second = Application.of(new GapBraces(), output);

            assertThat(
                Invariants.evaluate(unit, Javac.parse(sample, 25, "T.java"), first, second).failures()
            ).isEmpty();
        }
    }

    @Test
    void theHarnessFindsItByNameWithItsPairedChecker() {
        assertThat(Transformers.byId("gap-braces")).isInstanceOf(GapBraces.class);
        assertThat(new GapBraces().pairedChecker()).contains("multiline-body-braces");
    }

    private static void assertRepaired(String input, String expected) {
        TransformResult result = new GapBraces().transform(HarnessSupport.unit("T.java", input));

        assertThat(new String(result.output(), StandardCharsets.UTF_8)).isEqualTo(expected);
    }
}
