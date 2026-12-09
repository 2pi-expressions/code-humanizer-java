// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.apply;
import static com.twopiexpressions.humanizer.java.conformance.transform.CalibrationSupport.failures;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InsertBracesTest {

    @Test
    void bracesSingleStatementBodies() {
        String input = """
            class T {
                void m(int x) {
                    if (x > 0) x++; else if (x < 0) x--; else x = 0;
                    for (;;) x++;
                    while (x > 0) x--;
                    do x++; while (x < 5);
                    if (x > 1) if (x > 2) x++; else x--;
                }
            }
            """;
        String output = """
            class T {
                void m(int x) {
                    if (x > 0) { x++; } else if (x < 0) { x--; } else { x = 0; }
                    for (;;) { x++; }
                    while (x > 0) { x--; }
                    do { x++; } while (x < 5);
                    if (x > 1) { if (x > 2) { x++; } else { x--; } }
                }
            }
            """;

        assertThat(apply(new InsertBraces(), input)).isEqualTo(output);
    }

    @Test
    void keepsBracedBodiesAndBracesLabeledAndEmptyBodiesWhole() {
        String input = """
            class T {
                void m(int[] xs) {
                    for (int x : xs) { x++; }
                    outer: for (int x : xs) inner: while (x > 0) x--;
                    while (xs.length > 3) ;
                }
            }
            """;
        String output = """
            class T {
                void m(int[] xs) {
                    for (int x : xs) { x++; }
                    outer: for (int x : xs) { inner: while (x > 0) { x--; } }
                    while (xs.length > 3) { ; }
                }
            }
            """;

        assertThat(apply(new InsertBraces(), input)).isEqualTo(output);
        assertThat(failures(new InsertBraces(), input)).isEmpty();
    }

    @Test
    void declinesASourceJavacCannotParse() {
        String unparsable = "class T { void m() { if (a) b() }";
        TransformResult result = new InsertBraces().transform(CalibrationSupport.unit(unparsable));

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNSUPPORTED);
        assertThat(apply(new InsertBraces(), unparsable)).isEqualTo(unparsable);
    }

    @Test
    void passesTheInvariants() {
        assertThat(failures(new InsertBraces(), CalibrationSupport.SAMPLE)).isEmpty();
    }
}
