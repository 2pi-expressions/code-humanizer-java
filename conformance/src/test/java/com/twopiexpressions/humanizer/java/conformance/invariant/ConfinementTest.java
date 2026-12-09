// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult.LineRange;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfinementTest {

    private static final String INPUT = "a\nb\nc\nd\n";

    @Test
    void acceptsChangesInsideRegions() {
        assertThat(Confinement.violation(INPUT, "a\nB\nB2\nc\nd\n", List.of(new LineRange(2, 2)))).isEmpty();
        assertThat(
            Confinement.violation(INPUT, "a\nX\nY\nd\n", List.of(new LineRange(2, 2), new LineRange(3, 3)))
        ).isEmpty();
        assertThat(Confinement.violation(INPUT, "Z\n", List.of(new LineRange(1, 4)))).isEmpty();
    }

    @Test
    void rejectsChangesOutsideRegions() {
        assertThat(Confinement.violation(INPUT, "a\nB\nc\nD\n", List.of(new LineRange(2, 2))))
        .hasValueSatisfying(problem -> assertThat(problem).contains("input line 4"));

        assertThat(Confinement.violation("a\nb\n", "a\r\nB\n", List.of(new LineRange(2, 2))))
        .hasValueSatisfying(problem -> assertThat(problem).contains("input line 1"));
    }

    @Test
    void rejectsInvalidRegions() {
        assertThat(Confinement.violation(INPUT, INPUT, List.of(new LineRange(2, 3), new LineRange(3, 4))))
        .hasValueSatisfying(problem -> assertThat(problem).startsWith("Invalid region"));

        assertThat(Confinement.violation(INPUT, INPUT, List.of(new LineRange(5, 5))))
        .hasValueSatisfying(problem -> assertThat(problem).startsWith("Invalid region"));
    }

    @Test
    void withoutRegionsTheOutputMustEqualTheInput() {
        assertThat(Confinement.violation(INPUT, INPUT, List.of())).isEmpty();
        assertThat(Confinement.violation(INPUT, "a\n", List.of())).isPresent();
    }

    @Test
    void reportsDeletedOrReorderedUntouchedSections() {
        assertThat(Confinement.violation("head\nold\nfoot\n", "head\n", List.of(new LineRange(2, 2))))
        .contains("The output differs outside the reported regions at input line 3");

        assertThat(Confinement.violation(
            "head\nold\nunchanged\nold\nfoot\n",
            "head\nnew\nfoot\nunchanged\n",
            List.of(new LineRange(2, 2), new LineRange(4, 4))
        )).contains("The output differs outside the reported regions at input line 3");
    }

    @Test
    void reportsAnOutputTooShortForTheUntouchedHeadOrLongerThanAnUnchangedInput() {
        assertThat(Confinement.violation(INPUT, "a\n", List.of(new LineRange(3, 3))))
        .contains("The output differs outside the reported regions at input line 2");

        assertThat(Confinement.violation(INPUT, INPUT + "e\n", List.of()))
        .contains("The output differs outside the reported regions at input line 5");
    }

    @Test
    void rejectsRangesWithNoValidOneBasedInterval() {
        assertThatThrownBy(() -> new LineRange(0, 1)).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Invalid line range 0-1");

        assertThatThrownBy(() -> new LineRange(3, 2)).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Invalid line range 3-2");
    }
}
