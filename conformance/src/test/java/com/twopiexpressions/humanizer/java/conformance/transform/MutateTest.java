// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.invariant.HardFailure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MutateTest {

    private static final String SOURCE = """
        class T {
            int a = 12; // one two
            /** Doc. */
            void m() {
                a = a + 1;
            }
            void n() {
            }
        }
        """;

    @ParameterizedTest
    @CsvSource(
        {
            "renameIdentifier, I6",
            "swapOperator, I6",
            "respellNumber, I6",
            "dropCommentWord, I7",
            "moveDocComment, I7",
            "changeLineEnding, I5",
            "deleteSemicolon, I2",
        }
    )
    void eachMutationBreaksItsInvariant(String mutation, String invariant) {
        Prepared prepared = Prepared.of(CalibrationSupport.unit(SOURCE)).orElseThrow();
        String mutated = Mutate.mutation(mutation).apply(prepared).orElseThrow();

        assertThat(mutated).isNotEqualTo(SOURCE);
        assertThat(CalibrationSupport.failuresBetween(SOURCE, mutated)).extracting(HardFailure::kind).contains(
            invariant
        );
    }

    @Test
    void declinesAnUnparsableSourceAndKeepsOneWithoutCandidates() {
        assertThat(new Mutate().transform(CalibrationSupport.unit("class T {")).status()).isEqualTo(
            TransformResult.Status.UNSUPPORTED
        );

        TransformResult result = new Mutate().transform(CalibrationSupport.unit("class T {}"));

        assertThat(result.status()).isEqualTo(TransformResult.Status.UNCHANGED);
        assertThat(result.expectedFailure()).isEmpty();
    }

    @Test
    void swapsTheFirstOperatorWrittenOutsideComments() {
        String source = "class T {\n    int a = b * c;\n    int d = e \\u002B f;\n    int g = h /* + */ + i;\n}\n";

        assertThat(mutate("swapOperator", source)).isEqualTo(source.replace("/* + */ + i", "/* + */ - i"));
    }

    @Test
    void dropsAWordOnlyFromACommentThatStaysWellFormed() {
        String source = "class T {\n    // \\u0041 escaped words\n    /* *x/ */\n    // kept words\n}\n";

        assertThat(mutate("dropCommentWord", source)).isEqualTo(source.replace("// kept words", "//  words"));
    }

    @Test
    void movesTheDocCommentToTheFirstUndocumentedMemberAfterIt() {
        String source = "class T {\n    /** Doc. */\n    int a;\n    void m() {}\n    void n() {}\n}\n";

        assertThat(mutate("moveDocComment", source)).isEqualTo(
            "class T {\n    \n    int a;\n    /** Doc. */ void m() {}\n    void n() {}\n}\n"
        );
    }

    @Test
    void skipsMembersBeforeTheDocCommentAndMixedLineEndings() {
        String source = "class T {\n    void before() {}\n    /** Doc. */\n    int a;\n    void after() {}\n}\n";
        Prepared mixed = Prepared.of(CalibrationSupport.unit("class T {\r\n}\n")).orElseThrow();

        assertThat(mutate("moveDocComment", source)).isEqualTo(
            "class T {\n    void before() {}\n    \n    int a;\n    /** Doc. */ void after() {}\n}\n"
        );
        assertThat(Mutate.mutation("changeLineEnding").apply(mixed)).isEmpty();
    }

    @Test
    void deletesTheSemicolonOfTheFirstStatementThatEndsWithOne() {
        String source = "class T {\n    void m() {\n        for (int i = 0; i < 1; i++) {}\n        go();\n    }\n}\n";

        assertThat(mutate("deleteSemicolon", source)).isEqualTo(source.replace("go();", "go()"));
    }

    @Test
    void renamesTheFirstIdentifierWrittenInTheSource() {
        String source = "enum E {\n    A;\n    int x = y;\n}\n";

        assertThat(mutate("renameIdentifier", source)).isEqualTo(source.replace("= y;", "= yMut;"));
    }

    private static String mutate(String mutation, String source) {
        Prepared prepared = Prepared.of(CalibrationSupport.unit(source)).orElseThrow();
        return Mutate.mutation(mutation).apply(prepared).orElseThrow();
    }

    @Test
    void theTransformNamesTheInvariantItBreaks() {
        TransformResult result = new Mutate().transform(CalibrationSupport.unit(SOURCE));

        assertThat(result.status()).isEqualTo(TransformResult.Status.CHANGED);
        assertThat(result.expectedFailure()).isPresent();
    }
}
