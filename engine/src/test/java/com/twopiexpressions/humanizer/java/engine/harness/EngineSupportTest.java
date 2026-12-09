// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.harness;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult.LineRange;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformers;
import com.twopiexpressions.humanizer.java.engine.RepairResult;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import java.util.List;
import org.junit.jupiter.api.Test;

class EngineSupportTest {

    private static final String INPUT = "a\nb\nc\nd\ne\n";

    @Test
    void marksTheLinesOfAReplacement() {
        assertThat(regions(pass(new Edit(2, 3, "x")))).containsExactly(new LineRange(2, 2));
    }

    @Test
    void marksTheLineOfAnInsertion() {
        assertThat(regions(pass(Edit.insert(4, "  ")))).containsExactly(new LineRange(3, 3));
    }

    @Test
    void marksTheNextLineWhenJoiningLines() {
        assertThat(regions(pass(new Edit(3, 4, " ")))).containsExactly(new LineRange(2, 3));
    }

    @Test
    void mapsLaterPassesBackToTheInput() {
        List<LineRange> ranges = regions(
            pass(Edit.insert(0, "z\n")),
            pass(new Edit(10, 11, "y"))
        );

        assertThat(ranges).containsExactly(new LineRange(1, 1), new LineRange(5, 5));
    }

    @Test
    void marksTheNextLineWhenAnEarlierPassInsertedAtItsStartAndALaterOneRemovesTheLineBefore() {
        List<LineRange> ranges = regions(
            pass(Edit.insert(4, "  ")),
            pass(new Edit(2, 4, ""))
        );

        assertThat(ranges).containsExactly(new LineRange(2, 3));
    }

    @Test
    void reportsNothingWithoutPasses() {
        assertThat(regions()).isEmpty();
    }

    @Test
    void theHarnessFindsTheComponentsByName() {
        assertThat(Transformers.byId("humanizer-repair")).isInstanceOf(HumanizerRepair.class);
        assertThat(Checkers.byId("humanizer")).isInstanceOf(HumanizerChecker.class);
    }

    private static RepairResult.Pass pass(Edit... edits) {
        return new RepairResult.Pass("t", List.of(edits));
    }

    private static List<LineRange> regions(RepairResult.Pass... passes) {
        return EngineSupport.regions(INPUT, List.of(passes));
    }
}
