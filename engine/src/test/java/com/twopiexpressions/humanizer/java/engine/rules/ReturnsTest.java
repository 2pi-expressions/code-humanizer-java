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
 * A return expression that continued on lines of its own could only be written as continuation lines, and one too long
 * for its line, such as a chain of {@code &&} operands, could not be broken at all, since repair adds no parentheses.
 * With return parentheses on, the default, {@code return (} and {@code );} hold the expression as a block. These tests
 * run every standard rule, so that the block layout and long-line rules settle with the parentheses.
 */
class ReturnsTest {

    private static final Configuration ON = Texts.BASE;
    private static final Configuration OFF = Texts.BASE.toBuilder().returnParentheses(false).build();
    private static final Configuration NARROW = ON.toBuilder().maxLineLength(40).build();

    @Test
    void wrapsReturnsByDefault() {
        assertThat(Configuration.defaults().returnParentheses()).isTrue();
    }

    @Test
    void leavesReturnsAloneWhenOff() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha
                    && beta;
                }
            }
            """;

        assertThat(rules(text, OFF)).doesNotContain(Parentheses.RETURN);
        assertThat(repair(text, OFF)).isEqualTo(text);
    }

    @Test
    void wrapsAReturnExpressionThatContinuesOnLinesOfItsOwn() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta, boolean gamma) {
                    return alpha
                    && beta
                    && gamma;
                }
            }
            """;

        assertThat(rules(text, ON)).containsExactly(Parentheses.RETURN);
        assertThat(repair(text, ON)).isEqualTo("""
            class T {
                boolean m(boolean alpha, boolean beta, boolean gamma) {
                    return (
                        alpha
                        && beta
                        && gamma
                    );
                }
            }
            """);
    }

    @Test
    void wrapsAnExpressionThatBeginsOnTheLineAfterReturn() {
        String text = """
            class T {
                int m(int alpha) {
                    return
                        alpha + 1;
                }
            }
            """;

        assertThat(repair(text, ON.toBuilder().continuationUnits(1).build())).isEqualTo("""
            class T {
                int m(int alpha) {
                    return (
                        alpha + 1
                    );
                }
            }
            """);
    }

    @Test
    void wrapsAMethodChainThatContinuesOnLinesOfItsOwn() {
        String text = """
            class T {
                Object m(java.util.List<String> names) {
                    return names.stream()
                    .filter(String::isEmpty)
                    .findFirst();
                }
            }
            """;

        assertThat(repair(text, ON)).isEqualTo("""
            class T {
                Object m(java.util.List<String> names) {
                    return (
                        names.stream()
                        .filter(String::isEmpty)
                        .findFirst()
                    );
                }
            }
            """);
    }

    @Test
    void keepsTheContinuationIndentationOfTheExpressionsLaterLines() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return alpha
                            && beta;
                }
            }
            """;

        assertThat(repair(text, ON.toBuilder().continuationUnits(2).build())).isEqualTo("""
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

    @Test
    void leavesReturnsWhoseLinesBelongToBlocksInsideThem() {
        String text = """
            class T {
                Object m(int alpha) {
                    if (alpha > 0) {
                        return compute(
                            alpha,
                            alpha
                        );
                    }
                    if (alpha > 1) {
                        return () -> {
                            run();
                        };
                    }
                    if (alpha > 2) {
                        return new Object() {
                            int x;
                        };
                    }
                    return \"""
                        text
                        \""";
                }
            }
            """;

        assertThat(rules(text, ON)).doesNotContain(Parentheses.RETURN);
    }

    @Test
    void acceptsAReturnExpressionInParenthesesAlready() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return (
                        alpha
                        && beta
                    );
                }
            }
            """;

        assertThat(check(text, ON)).isEmpty();
    }

    @Test
    void opensTheParenthesesOfALongReturnInsteadOfAddingMore() {
        String text = """
            class T {
                boolean m() {
                    return (alpha && betamax && gamma);
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                boolean m() {
                    return (
                        alpha && betamax && gamma
                    );
                }
            }
            """);
    }

    @Test
    void laysOutContinuationLinesInsideParenthesesWithoutAddingMore() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return (alpha
                    && beta);
                }
            }
            """;

        assertThat(rules(text, ON)).doesNotContain(Parentheses.RETURN);
        assertThat(repair(text, ON)).isEqualTo("""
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

    @Test
    void wrapsAReturnWhoseParenthesesHoldOnlyPartOfIt() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return (alpha)
                    && (beta);
                }
            }
            """;

        assertThat(repair(text, ON)).isEqualTo("""
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return (
                        (alpha)
                        && (beta)
                    );
                }
            }
            """);
    }

    @Test
    void reportsWithoutRepairAReturnWithACommentInTheWay() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return /* both */ alpha
                    && beta;
                }
            }
            """;

        List<Finding> findings = check(text, ON);
        assertThat(findings).extracting(Finding::rule).containsExactly(Parentheses.RETURN);
        assertThat(findings.get(0).repairable()).isFalse();
    }

    @Test
    void keepsACommentAfterReturnAfterTheOpeningParenthesis() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return // both
                    alpha
                    && beta;
                }
            }
            """;

        assertThat(repair(text, ON)).isEqualTo("""
            class T {
                boolean m(boolean alpha, boolean beta) {
                    return ( // both
                        alpha
                        && beta
                    );
                }
            }
            """);
    }

    @Test
    void wrapsTheReturnOfABodyBracedForIt() {
        String text = """
            class T {
                boolean m(boolean alpha, boolean beta) {
                    if (alpha)
                        return alpha
                            && beta;
                    return beta;
                }
            }
            """;

        assertThat(repair(text, ON.toBuilder().continuationUnits(1).build())).isEqualTo("""
            class T {
                boolean m(boolean alpha, boolean beta) {
                    if (alpha) {
                        return (
                            alpha
                            && beta
                        );
                    }
                    return beta;
                }
            }
            """);
    }

    @Test
    void breaksTheOuterOperatorAndKeepsTheSeparatorWithTheNextTerm() {
        String text = """
            class T {
                String qualified(String table) {
                    return %s;
                }
            }
            """.formatted(
                "PostgresqlPhysicalNames.quote(PostgresqlPhysicalNames.DATA_SCHEMA)"
                + " + '.' + PostgresqlPhysicalNames.quote(table)"
            );

        String repaired = repair(text, ON);
        assertThat(repaired).isEqualTo("""
            class T {
                String qualified(String table) {
                    return (
                        PostgresqlPhysicalNames.quote(PostgresqlPhysicalNames.DATA_SCHEMA)
                        + '.' + PostgresqlPhysicalNames.quote(table)
                    );
                }
            }
            """);
        assertThat(check(repaired, ON)).isEmpty();

        String oneColumnOver = text.replace("DATA_SCHEMA", "NAMES");
        assertThat(oneColumnOver.lines().mapToInt(String::length).max()).hasValue(121);
        assertThat(repair(oneColumnOver, ON)).isEqualTo(repaired.replace("DATA_SCHEMA", "NAMES"));
    }

    @Test
    void keepsTheLiteralWhenTheCombinedContinuationExactlyFits() {
        String text = """
            class T {
                String m() {
                    return startingPrefix + '.' + abcdefghijklmnopqrst;
                }
            }
            """;
        Configuration config = NARROW.toBuilder().continuationUnits(2).build();

        String repaired = repair(text, config);
        assertThat(repaired).isEqualTo("""
            class T {
                String m() {
                    return (
                        startingPrefix
                        + '.' + abcdefghijklmnopqrst
                    );
                }
            }
            """);
        assertThat(check(repaired, config)).isEmpty();
    }

    @Test
    void keepsALeadingLiteralWithTheNextTermWhenTheWrappedExpressionFits() {
        String text = """
            class T {
                String m(String table) {
                    return '.' + String.valueOf(table);
                }
            }
            """;

        String repaired = repair(text, NARROW);
        assertThat(repaired).isEqualTo("""
            class T {
                String m(String table) {
                    return (
                        '.' + String.valueOf(table)
                    );
                }
            }
            """);
        assertThat(check(repaired, NARROW)).isEmpty();
    }

    @Test
    void breaksTheOuterOperatorEvenWhenOpeningTheCallWouldFit() {
        String text = """
            class T {
                boolean m() {
                    return alpha && check(beta, alpha);
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                boolean m() {
                    return (
                        alpha
                        && check(beta, alpha)
                    );
                }
            }
            """);
    }

    @Test
    void opensParenthesesAndBreaksTheOuterOperatorBeforeOpeningACall() {
        String text = """
            class T {
                boolean m() {
                    return alpha && betamax && check(gamma);
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                boolean m() {
                    return (
                        alpha && betamax
                        && check(gamma)
                    );
                }
            }
            """);
    }

    @Test
    void opensAnEnclosingCallBeforeSplittingItsArgument() {
        String text = """
            class T {
                boolean m() {
                    return choose(alpha && check(beta, alpha));
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                boolean m() {
                    return choose(
                        alpha && check(beta, alpha)
                    );
                }
            }
            """);
    }

    @Test
    void opensACallWhenItsOperandLineStillOverflows() {
        String text = """
            class T {
                boolean m() {
                    return alpha && check(alphabet, betamax, gamma);
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                boolean m() {
                    return (
                        alpha
                        && check(
                            alphabet, betamax, gamma
                        )
                    );
                }
            }
            """);
    }

    @Test
    void opensTheCallIfAnOperatorBreakWouldIndentItsArgumentPastTheLimit() {
        String text = """
            class T {
                boolean m() {
                    return ok && check(abcdefghijklmnopqrstuvwxyzab);
                }
            }
            """;

        String repaired = repair(text, NARROW);
        assertThat(repaired).isEqualTo("""
            class T {
                boolean m() {
                    return ok && check(
                        abcdefghijklmnopqrstuvwxyzab
                    );
                }
            }
            """);
        assertThat(check(repaired, NARROW)).isEmpty();
    }

    @Test
    void opensParenthesesWhenTheBlockOfACallDoesNotMakeItFit() {
        String text = """
            class T {
                Object m() {
                    return alphabet.betamaxim.compute(gamma);
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                Object m() {
                    return (
                        alphabet.betamaxim.compute(
                            gamma
                        )
                    );
                }
            }
            """);
    }

    @Test
    void opensTheBlockOfALongCallBeforeParentheses() {
        String text = """
            class T {
                Object m() {
                    return compute(alpha, beta, alpha);
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                Object m() {
                    return compute(
                        alpha, beta, alpha
                    );
                }
            }
            """);
    }

    @Test
    void opensParenthesesAroundALongExpressionWithoutBlocks() {
        String text = """
            class T {
                Object m() {
                    return some.alphabet.betamax.gamma;
                }
            }
            """;

        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                Object m() {
                    return (
                        some.alphabet.betamax.gamma
                    );
                }
            }
            """);
    }

    @Test
    void breaksALongOperationBeforeItsOperatorsWhenOff() {
        String text = """
            class T {
                boolean m() {
                    return alpha && betamax && gamma;
                }
            }
            """;
        Configuration off = NARROW.toBuilder().returnParentheses(false).build();

        assertThat(repair(text, off)).isEqualTo("""
            class T {
                boolean m() {
                    return alpha && betamax
                    && gamma;
                }
            }
            """);
    }

    @Test
    void measuresTheFloorOfAReturnLineWithItsParentheses() {
        String text = """
            class T {
                String m() {
                    return "a string literal";
                }
            }
            """;

        assertThat(LongLines.floors(new com.twopiexpressions.humanizer.java.engine.Layout(Texts.model(text), ON))[2])
        .isEqualTo(12 + "\"a string literal\"".length());

        assertThat(LongLines.floors(new com.twopiexpressions.humanizer.java.engine.Layout(Texts.model(text), OFF))[2])
        .isEqualTo("        return \"a string literal\";".length());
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
