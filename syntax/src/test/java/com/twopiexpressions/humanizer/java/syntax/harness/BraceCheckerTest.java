// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import java.util.List;
import org.junit.jupiter.api.Test;

class BraceCheckerTest {

    @Test
    void findsMultiLineBodiesOfEachKind() {
        String source = """
            class T {
                void m(boolean ready, int x) {
                    if (ready)
                        start();
                    else
                        pause(1);
                    for (int i = 0; i < x; i++)
                        start();
                    while (x > 0)
                        x--;
                    do
                        x++;
                    while (x < 3);
                    if (ready) start(); else pause(2);
                    while (ready)
                        ;
                }
                void start() {}
                void pause(int seconds) {}
            }
            """;

        assertThat(findings(source))
        .extracting(Finding::line, Finding::column, Finding::message, Finding::repairable)
        .containsExactly(
            tuple(4, 13, "A multi-line if body must be a block", true),
            tuple(6, 13, "A multi-line else body must be a block", true),
            tuple(8, 13, "A multi-line loop body must be a block", true),
            tuple(10, 13, "A multi-line loop body must be a block", true),
            tuple(12, 13, "A multi-line do body must be a block", true)
        );
    }

    @Test
    void explainsWhyAFindingIsNotRepairable() {
        String source = """
            class T {
                void m(boolean a, int x) {
                    if (a) call(
                        1);
                    if (a)
                        call(2);
                    // otherwise
                    else
                        call(3);
                    for (int i = 0; i < x; i++)
                        if (i > 1)
                            call(i); // c
                    if (a)
                        call(4); call(5);
                }
                void call(int n) {}
            }
            """;
        String prefix = "A multi-line if body must be a block; not repairable: ";

        assertThat(findings(source))
        .extracting(Finding::line, Finding::repairable, Finding::message)
        .containsExactly(
            tuple(3, false, prefix + "the body starts on its header's line"),
            tuple(6, false, prefix + "a comment on a line of its own precedes else"),
            tuple(9, true, "A multi-line else body must be a block"),
            tuple(11, true, "A multi-line loop body must be a block"),
            tuple(12, false, prefix + "something follows the body on its line, outside its statement"),
            tuple(14, false, prefix + "code follows the body on its line")
        );
    }

    @Test
    void theHarnessFindsItByName() {
        assertThat(Checkers.byId("multiline-body-braces")).isInstanceOf(BraceChecker.class);
    }

    private static List<Finding> findings(String source) {
        return BraceChecker.findings(HarnessSupport.model(source));
    }
}
