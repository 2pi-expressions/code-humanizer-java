// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.invariant.CanonicalTree;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Texts;
import org.junit.jupiter.api.Test;

/**
 * Repair adds parentheses around return expressions, assigned values, and operands of lower operators, and breaks
 * lines before operators. None of it may regroup an expression, as {@code (a + b) * c} becoming {@code a + b * c}
 * would. These tests repair expressions of mixed precedence, with parentheses of their own, at every line limit from
 * very narrow to wide, and require the program's tree, which records the grouping in its shape, to stay the same.
 */
class ProgramPreservationTest {

    private static final String SOURCE = """
        class T {
            boolean a1 = (alpha || betamax) && gamma || delta && (epsilon || zeta);
            int a2 = (alpha + betamax) * gamma - delta / (epsilon - zeta) + theta;
            String a3 = "prefix " + (alpha + betamax) + " middle " + gamma * delta + " suffix";
            int a4 = alpha - (betamax - gamma) - (delta - epsilon) * zeta << theta;
            Object a5 = ready ? (alpha ? betamax : gamma) : delta ? epsilon : zeta;
            long a6 = (long) (alpha + betamax) * -(gamma - delta) + ~epsilon;

            int m(int total) {
                total -= alpha * (betamax + gamma) - delta;
                total <<= alpha + betamax * gamma;
                total ^= (alpha | betamax) & gamma ^ delta;
                if ((alpha || betamax) && (gamma || delta) && epsilon instanceof String text && !text.isEmpty()) {
                    return (alpha + betamax) * (gamma - delta) / epsilon % zeta;
                }
                return compute(alpha + betamax * gamma, (delta - epsilon) * zeta) + theta * (alpha - betamax);
            }
        }
        """;

    @Test
    void keepsTheProgramAtEveryLineLimit() {
        String expected = canonical(SOURCE);
        StringBuilder all = new StringBuilder();
        for (int units : new int[] { 0, 1 }) {
            for (boolean parentheses : new boolean[] { true, false }) {
                for (int limit = 16; limit <= 80; limit += 4) {
                    Configuration config = (
                        Texts.BASE.toBuilder().maxLineLength(limit).continuationUnits(units)
                        .returnParentheses(parentheses).assignmentParentheses(parentheses)
                        .unfittable(Configuration.Unfittable.IMPROVE).build()
                    );
                    String repaired = new Engine(config, Rules.standard()).repair(Texts.model(SOURCE)).model().text();

                    all.append(repaired);

                    assertThat(canonical(repaired))
                    .as("limit %d, continuation %d, parentheses %s:%n%s", limit, units, parentheses, repaired)
                    .isEqualTo(expected);
                }
            }
        }
        assertThat(all.toString()).as("the repairs introduced every kind of parentheses")
        .contains("= (\n", "return (\n").containsPattern("\\n\\s*\\(\\n");
    }

    @Test
    void wouldNoticeARegrouping() {
        assertThat(canonical(SOURCE.replace("(alpha + betamax) * gamma", "alpha + betamax * gamma")))
        .isNotEqualTo(canonical(SOURCE));
    }

    private static String canonical(String text) {
        ParsedSource parsed = Javac.parse(text, 25, "T.java");
        assertThat(parsed.errors()).as(text).isEmpty();
        return CanonicalTree.of(parsed);
    }
}
