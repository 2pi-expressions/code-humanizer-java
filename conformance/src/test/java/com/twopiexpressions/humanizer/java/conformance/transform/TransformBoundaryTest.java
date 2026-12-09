// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransformBoundaryTest {

    @Test
    void capturesBrokenTransformsAtTheCalibrationBoundary() {
        SourceUnit source = CalibrationSupport.unit(CalibrationSupport.SAMPLE);
        for (boolean overflow : List.of(false, true)) {
            Transformer transformer = new Transformer() {
                @Override
                public String id() {
                    return "broken";
                }

                @Override
                public TransformResult transform(SourceUnit unit) {
                    if (overflow) {
                        throw new StackOverflowError("Exceeded the transform's nesting capacity");
                    }
                    return null;
                }
            };
            Application result = Application.of(transformer, source);

            assertThat(result.result()).isNull();
            if (overflow) {
                assertThat(result.crash()).isInstanceOf(StackOverflowError.class)
                .hasMessage("Exceeded the transform's nesting capacity");
            } else {
                assertThat(result.crash()).isInstanceOf(NullPointerException.class)
                .hasMessage("The transform returned null");
            }
        }
    }

    @Test
    void rejectsConflictingCalibrationEditsAndKeepsInsertionOrder() {
        String source = "class T {}\n";

        assertThat(TextEdit.apply(source, List.of(new TextEdit(6, 6, "A"), new TextEdit(6, 6, "B"))))
        .isEqualTo("class ABT {}\n");

        assertThatThrownBy(
            () -> TextEdit.apply(source, List.of(new TextEdit(0, 7, "record T"), new TextEdit(6, 7, "R")))
        )
        .isInstanceOf(IllegalArgumentException.class).hasMessage("Overlapping edits at offset 6");
    }
}
