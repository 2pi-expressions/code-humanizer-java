// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Settings;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Breaks at the lowest-precedence operator on the line's own level, with short literals kept beside the next term
 * when they fit. These tests run every standard rule with continuation indentation 1 and assignment parentheses off.
 */
class OperatorBreaksTest {

    private static final Configuration NARROW = (
        Texts.BASE.toBuilder().maxLineLength(40).continuationUnits(1)
        .assignmentParentheses(false).build()
    );

    @Test
    void settlesDeepContinuedCallsWithinTheWidthBudget() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");
        Path example = Path.of("deep-width-candidates/WidthCascade.java");
        String input = Files.readString(samples.resolve("input").resolve(example));
        String expected = Files.readString(samples.resolve("expected").resolve(example));
        Configuration config = Settings.configuration(Map.of(
            "max-line-length", "38", "unfittable", "unchanged", "blank-lines", "empty"
        ));
        var model = Texts.model(input, "WidthCascade.java");
        Engine engine = new Engine(config, LongLines.rules());

        assertTimeoutPreemptively(
            Duration.ofSeconds(10),
            () -> {
                var result = engine.repair(model);
                assertThat(result.model().text()).isEqualTo(expected);
                assertThat(engine.repair(result.model()).changed()).isFalse();
            }
        );
    }

    @Test
    void breaksBeforeTheOperatorOfLowestPrecedence() {
        String text = """
            class T {
                void m() {
                    boolean ready = alpha && beta || gamma && delta;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    boolean ready = alpha && beta
                        || gamma && delta;
                }
            }
            """);
    }

    @Test
    void breaksBeforeTheLastOfOperatorsOfEqualPrecedenceThatLeavesTheLineFitting() {
        String text = """
            class T {
                void m() {
                    int total = alpha + beta + gamma + delta;
                    int sum = alphabet + betamax - gamma + delta;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    int total = alpha + beta + gamma
                        + delta;
                    int sum = alphabet + betamax
                        - gamma + delta;
                }
            }
            """);
    }

    @Test
    void breaksBothPartsOfAConditional() {
        String text = """
            class T {
                void m() {
                    String s = ready ? first : secondary;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    String s = ready
                        ? first
                        : secondary;
                }
            }
            """);
    }

    @Test
    void breaksTheOuterOperatorBeforeOpeningAParenthesizedOperand() {
        String text = """
            class T {
                void m() {
                    boolean ok = (alpha || beta) && gamma;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    boolean ok = (alpha || beta)
                        && gamma;
                }
            }
            """);
    }

    @Test
    void leavesALiteralOnTheFirstLineWhenTheNextTermWouldNotFitWithIt() {
        String text = """
            class T {
                void m() {
                    int value = alpha + 1000 + twentycharactername;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    int value = alpha + 1000
                        + twentycharactername;
                }
            }
            """);
    }

    @Test
    void leavesACommentedLiteralOnItsOriginalSideOfTheBreak() {
        String text = """
            class T {
                void m() {
                    int value = alpha + 1 /* one */ + betamax;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    int value = alpha + 1 /* one */
                        + betamax;
                }
            }
            """);
    }

    @Test
    void keepsALiteralWithItsHigherPrecedenceOperator() {
        String text = """
            class T {
                void m() {
                    int value = alphabetical * 1 + betamax;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    int value = alphabetical * 1
                        + betamax;
                }
            }
            """);
    }

    @Test
    void preservesValidOperatorLinesWithSeparatedLiterals() {
        String text = """
            class T {
                void m() {
                    int value = alphabet
                        + 1
                        + betamax;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo(text);
    }

    @Test
    void breaksOperatorsWhenTheBlocksDoNotMakeItFit() {
        String text = """
            class T {
                void m() {
                    boolean x = alpha && betamax && check(gamma);
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    boolean x = alpha && betamax
                        && check(gamma);
                }
            }
            """);
    }

    @Test
    void breaksTheOperatorsOfAReturnInsideItsParentheses() {
        String text = """
            class T {
                boolean m() {
                    return alphabet && betamax && gammaray && on;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                boolean m() {
                    return (
                        alphabet && betamax
                        && gammaray && on
                    );
                }
            }
            """);
    }

    @Test
    void wrapsAnOperandOfALowerOperatorInParenthesesWhenItBreaks() {
        String text = """
            class T {
                void m() {
                    boolean ready = alphabet && betamax && gamma || delta;
                }
            }
            """;

        assertThat(repair(text)).isEqualTo("""
            class T {
                void m() {
                    boolean ready = (
                        alphabet && betamax && gamma
                    )
                        || delta;
                }
            }
            """);
    }

    @Test
    void measuresTheFloorOfALineWithItsOperatorsBroken() {
        String text = """
            class T {
                void m() {
                    int total = alpha + beta + gamma + delta;
                }
            }
            """;

        assertThat(LongLines.floors(new Layout(Texts.model(text), NARROW))[2]).isEqualTo(
            "        int total = alpha".length()
        );
    }

    private static String repair(String text) {
        Engine engine = new Engine(NARROW, Rules.standard());
        String repaired = engine.repair(Texts.model(text)).model().text();
        assertThat(engine.repair(Texts.model(repaired)).model().text()).as("a second repair changes nothing").isEqualTo(
            repaired
        );
        assertThat(engine.check(Texts.model(repaired))).as("nothing left to report").isEmpty();
        return repaired;
    }
}
