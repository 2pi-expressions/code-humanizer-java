// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.corpus.Style;
import com.twopiexpressions.humanizer.java.conformance.invariant.HardFailure;
import com.twopiexpressions.humanizer.java.conformance.invariant.Invariants;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * Shared inputs and helpers for transform tests.
 */
final class CalibrationSupport {

    /**
     * A program with comments of several shapes, a text block, and single-statement bodies.
     */
    static final String SAMPLE = """
        package p;

        /** Doc. */
        class T {
            int a = 1; // trailing
            /* block */ int b = 2; // after block
            String s = \"""
                text // not a comment
                \""";

            int m(int x) { // opens
                if (x > 0) return 1; else if (x < 0) return -1;
                for (int i = 0; i < x; i++) a++;
                while (a > 10) a--;
                do a++; while (a < 5);
                return 0;
            }
        }
        """;

    private CalibrationSupport() {
        // Static methods only.
    }

    static SourceUnit unit(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return new SourceUnit("t", "", Path.of("unused"), Path.of("T.java"), bytes, 25, Style.HUMANE);
    }

    static String apply(Transformer transformer, String text) {
        return new String(transformer.transform(unit(text)).output(), StandardCharsets.UTF_8);
    }

    /**
     * Applies a transform twice, as a run does, and returns the hard failures.
     *
     * @param transformer the transform to apply
     * @param text the source text
     *
     * @return the hard failures
     */
    static List<HardFailure> failures(Transformer transformer, String text) {
        SourceUnit input = unit(text);
        Application first = Application.of(transformer, input);
        Application second = Application.of(transformer, input.withContent(Path.of("unused"), first.result().output()));
        return Invariants.evaluate(input, Javac.parse(text, 25, "T.java"), first, second).failures();
    }

    /**
     * The hard failures of a change from one text to another, assuming idempotence.
     *
     * @param input the text before the change
     * @param output the text after the change
     *
     * @return the hard failures
     */
    static List<HardFailure> failuresBetween(String input, String output) {
        Application applied = new Application(TransformResult.changed(output.getBytes(StandardCharsets.UTF_8)), null);
        return Invariants.evaluate(unit(input), Javac.parse(input, 25, "T.java"), applied, applied).failures();
    }
}
