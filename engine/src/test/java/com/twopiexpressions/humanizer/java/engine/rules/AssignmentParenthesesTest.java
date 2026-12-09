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

/**
 * An assigned value that continued on lines of its own could only be written as continuation lines, as a return
 * expression could. With assignment parentheses on, the default, {@code = (} and {@code );} hold it as a block: a
 * variable's initializer, and the right side of an assignment statement, compound ones too. These tests run every
 * standard rule.
 */
class AssignmentParenthesesTest {

    private static final Configuration ON = Texts.BASE;
    private static final Configuration OFF = Texts.BASE.toBuilder().assignmentParentheses(false).build();
    private static final Configuration NARROW = ON.toBuilder().maxLineLength(40).build();

    @Test
    void wrapsAssignedValuesByDefault() {
        assertThat(Configuration.defaults().assignmentParentheses()).isTrue();
    }

    @Test
    void wrapsInitializersAndAssignmentsThatContinueOnLinesOfTheirOwn() {
        String text = """
            class T {
                private static final String MESSAGE =
                "a message";

                void m(boolean alpha, boolean beta, int total, int value) {
                    boolean all = alpha
                    && beta;
                    all = alpha
                    || beta;
                    total +=
                    value;
                }
            }
            """;

        assertThat(rules(text, ON)).contains(Parentheses.ASSIGNMENT);
        assertThat(repair(text, ON)).isEqualTo("""
            class T {
                private static final String MESSAGE = (
                    "a message"
                );

                void m(boolean alpha, boolean beta, int total, int value) {
                    boolean all = (
                        alpha
                        && beta
                    );
                    all = (
                        alpha
                        || beta
                    );
                    total += (
                        value
                    );
                }
            }
            """);
    }

    @Test
    void wrapsTheValueOfEveryCompoundAssignment() {
        for (String operator : List.of("+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<=", ">>=", ">>>=")) {
            String text = """
                class T {
                    void m(int total, int alpha, int beta) {
                        total %s alpha
                        + beta;
                    }
                }
                """.formatted(operator);

            assertThat(repair(text, ON)).as(operator).isEqualTo("""
                class T {
                    void m(int total, int alpha, int beta) {
                        total %s (
                            alpha
                            + beta
                        );
                    }
                }
                """.formatted(operator));
        }
    }

    @Test
    void leavesAssignmentsWhoseLinesBelongToBlocksAndHeaders() {
        String text = """
            class T {
                int[] table = {
                    1,
                };

                Object computed = compute(
                    1
                );

                Runnable later = () -> {
                    go();
                };

                boolean both = (
                    alpha
                    && beta
                );

                enum Level {
                    LOW(1),
                    HIGH(2),
                }

                void m() {
                    for (int i = 0
                        + 1; i < 2; i++) {
                        go();
                    }
                }
            }
            """;

        assertThat(rules(text, ON)).doesNotContain(Parentheses.ASSIGNMENT);
    }

    @Test
    void leavesAssignmentsAloneWhenOff() {
        String text = """
            class T {
                void m(boolean alpha, boolean beta) {
                    boolean all = alpha
                    && beta;
                }
            }
            """;

        assertThat(rules(text, OFF)).doesNotContain(Parentheses.ASSIGNMENT);
        assertThat(repair(text, OFF)).isEqualTo(text);
    }

    @Test
    void opensParenthesesAroundALongValueBeforeItsOperators() {
        String text = """
            class T {
                void m() {
                    boolean ready = alphabet && betamax && gamma || delta;
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                void m() {
                    boolean ready = (
                        alphabet && betamax && gamma
                        || delta
                    );
                }
            }
            """);
    }

    @Test
    void opensTheBlockOfALongCallBeforeParentheses() {
        String text = """
            class T {
                void m() {
                    Object result = compute(alpha, beta);
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                void m() {
                    Object result = compute(
                        alpha, beta
                    );
                }
            }
            """);
    }

    private static List<Finding> check(String text, Configuration config) {
        return new Engine(config, Rules.standard()).check(Texts.model(text));
    }

    private static List<String> rules(String text, Configuration config) {
        return check(text, config).stream().map(Finding::rule).toList();
    }

    private static String repair(String text, Configuration config) {
        Engine engine = new Engine(config, Rules.standard());
        String repaired = engine.repair(Texts.model(text)).model().text();
        assertThat(engine.repair(Texts.model(repaired)).model().text()).as("a second repair changes nothing").isEqualTo(
            repaired
        );
        return repaired;
    }
}
