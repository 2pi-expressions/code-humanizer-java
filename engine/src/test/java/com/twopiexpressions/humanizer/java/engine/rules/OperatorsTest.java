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
 * An operator could end a line as well as begin the next one, and both were accepted. At the end of a line it is
 * easily overlooked, and adding an operand after the last one changes that line too. These tests run every standard
 * rule, so that the operator's move settles with the indentation and return rules.
 */
class OperatorsTest {

    private static final Configuration CONTINUED = (
        Texts.BASE.toBuilder().continuationUnits(1).returnParentheses(false)
        .assignmentParentheses(false).build()
    );

    @Test
    void acceptsOperatorsThatBeginLines() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta, int gamma) {
                    boolean all = alpha
                        && beta
                        || gamma > 0
                        && gamma instanceof Integer;
                    int count =
                        gamma + 1;
                    return all
                        ? alpha
                        : beta;
                }
            }
            """;

        assertThat(rules(text, CONTINUED)).isEmpty();
    }

    @Test
    void movesAnOperatorThatEndsALineToTheStartOfTheNext() {
        String text = """
            class T {
                String m(boolean alpha, boolean beta, String name) {
                    boolean all = alpha &&
                        beta ||
                        name instanceof
                            String;
                    String s = "a" +
                        name;
                    int bits = 1 >>
                        2;
                    return all ?
                        s :
                        name;
                }
            }
            """;

        assertThat(rules(text, CONTINUED)).contains(Operators.LINE);
        assertThat(repair(text, CONTINUED)).isEqualTo("""
            class T {
                String m(boolean alpha, boolean beta, String name) {
                    boolean all = alpha
                        && beta
                        || name
                        instanceof String;
                    String s = "a"
                        + name;
                    int bits = 1
                        >> 2;
                    return all
                        ? s
                        : name;
                }
            }
            """);
    }

    @Test
    void keepsACommentAfterTheOperatorOnItsLine() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha && // the first
                        beta;
                }
            }
            """;

        assertThat(repair(text, CONTINUED)).isEqualTo("""
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha // the first
                        && beta;
                }
            }
            """);
    }

    @Test
    void joinsTheRightOperandToAnOperatorOnALineOfItsOwn() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha
                        &&
                        beta;
                }
            }
            """;

        assertThat(repair(text, CONTINUED)).isEqualTo("""
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha
                        && beta;
                }
            }
            """);
    }

    @Test
    void reportsWithoutRepairAnOperatorOnALineOfItsOwnBeforeAComment() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha
                        && // the second
                        beta;
                }
            }
            """;

        List<Finding> findings = check(text, CONTINUED);
        assertThat(findings).extracting(Finding::rule).containsExactly(Operators.LINE);
        assertThat(findings.get(0).repairable()).isFalse();
    }

    @Test
    void leavesAssignmentsAndTypeOperatorsAlone() {
        String text = """
            class T<A extends Comparable<A> &
                Cloneable> {
                int total =
                    1;

                void m() {
                    try {
                        run();
                    } catch (IllegalStateException |
                        IllegalArgumentException e) {
                        total +=
                            2;
                    }
                }
            }
            """;

        assertThat(rules(text, CONTINUED)).doesNotContain(Operators.LINE);
    }

    @Test
    void movesTheOperatorsOfAReturnThatParenthesesWrap() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha &&
                    beta;
                }
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return (
                        alpha
                        && beta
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
