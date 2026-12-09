// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.syntax.Edit;
import java.util.BitSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScopedEditsTest {

    private static final String SOURCE = "class T {\n    int a;\n    int b;\n}\n";

    @Test
    void preservesTheOutsideLineWhenInsertingCompleteCrLfLinesAtItsStart() {
        Layout input = layout(SOURCE);
        ScopedEdits scope = new ScopedEdits(input, selection(2, RepairScope.Spillover.STRICT));
        int boundary = input.line(3).start();
        String insertion = "    int c;\r\n";
        Edit add = new Edit(boundary, boundary, insertion);

        assertThat(impact(scope, input, add)).isEqualTo(new ScopedEdits.Impact(true, true, 0));

        String edited = SOURCE.substring(0, boundary) + insertion + SOURCE.substring(boundary);
        Layout after = layout(edited);
        scope.advance(input, List.of(add), edited.length());
        int inserted = edited.indexOf("c;");

        assertThat(impact(scope, after, new Edit(inserted, inserted + 1, "d")))
        .isEqualTo(new ScopedEdits.Impact(true, true, 0));

        int outside = edited.indexOf("b;");

        assertThat(impact(scope, after, new Edit(outside, outside + 1, "e")))
        .isEqualTo(new ScopedEdits.Impact(false, false, 1));
    }

    @Test
    void countsAnOutsideLineIfAnEditWouldJoinItToTheChangedLine() {
        Layout input = layout(SOURCE);
        int start = input.line(2).start();
        int boundary = input.line(3).start();
        Edit join = new Edit(boundary - 1, boundary, " ");
        Edit replace = new Edit(start, boundary, "    int c;\n");
        Edit delete = new Edit(start, boundary, "");

        ScopedEdits strict = new ScopedEdits(input, selection(2, RepairScope.Spillover.STRICT));
        assertThat(impact(strict, input, join)).isEqualTo(new ScopedEdits.Impact(true, false, 1));
        assertThat(impact(strict, input, replace)).isEqualTo(new ScopedEdits.Impact(true, true, 0));
        assertThat(impact(strict, input, delete)).isEqualTo(new ScopedEdits.Impact(true, true, 0));

        ScopedEdits minimal = new ScopedEdits(input, selection(2, RepairScope.Spillover.MINIMAL));
        assertThat(impact(minimal, input, join)).isEqualTo(new ScopedEdits.Impact(true, true, 1));
    }

    @Test
    void assignsInsertedCrLinesToTheSelectedLineOnTheRight() {
        Layout input = layout(SOURCE);
        ScopedEdits scoped = new ScopedEdits(input, selection(3, RepairScope.Spillover.STRICT));
        int boundary = input.line(3).start();
        Edit insert = Edit.insert(boundary, "    int added;\r");

        assertThat(impact(scoped, input, insert)).isEqualTo(new ScopedEdits.Impact(true, true, 0));
    }

    @Test
    void reportsASelectedFindingEvenIfItsOnlyEditFallsOutsideTheSelection() {
        Layout input = layout(SOURCE);
        int selected = SOURCE.indexOf("a;");
        int outside = SOURCE.indexOf("b;");
        Violation repair = Violation.repairable(
            input,
            "test",
            selected,
            selected + 1,
            "change a related declaration",
            List.of(
                new Edit(outside, outside + 1, "c")
            )
        );

        assertThat(new ScopedEdits(input, selection(2, RepairScope.Spillover.STRICT)).impact(input, repair))
        .isEqualTo(new ScopedEdits.Impact(true, false, 1));
    }

    @Test
    void distinguishesPhysicalLineInsertionAndDeletionFromJoiningLines() {
        Layout input = layout(SOURCE);
        int start = input.line(2).start();
        int next = input.line(3).start();
        int end = SOURCE.length();
        ScopedEdits left = new ScopedEdits(input, selection(2, RepairScope.Spillover.STRICT));
        assertThat(impact(left, input, Edit.insert(next, "    "))).isEqualTo(new ScopedEdits.Impact(false, false, 1));
        assertThat(impact(left, input, new Edit(start + 4, next, ""))).isEqualTo(
            new ScopedEdits.Impact(true, false, 1)
        );

        BitSet both = new BitSet();
        both.set(2, 4);
        ScopedEdits adjacent = new ScopedEdits(input, new RepairScope(both, RepairScope.Spillover.STRICT));
        assertThat(impact(adjacent, input, Edit.insert(next, "\n"))).isEqualTo(new ScopedEdits.Impact(true, true, 0));

        ScopedEdits last = new ScopedEdits(input, selection(4, RepairScope.Spillover.STRICT));
        assertThat(impact(last, input, new Edit(end - 1, end, ""))).isEqualTo(new ScopedEdits.Impact(true, true, 0));
    }

    @Test
    void usesTheFirstPhysicalLineForAnEmptyFile() {
        Layout empty = layout("");
        ScopedEdits scope = new ScopedEdits(empty, selection(1, RepairScope.Spillover.STRICT));

        assertThat(impact(scope, empty, new Edit(0, 0, "\n")))
        .isEqualTo(new ScopedEdits.Impact(true, true, 0));
    }

    @Test
    void rejectsLineZeroAndCopiesTheSelectionInBothDirections() {
        BitSet lines = new BitSet();
        lines.set(1);
        RepairScope scope = new RepairScope(lines, RepairScope.Spillover.STRICT);
        lines.set(0);

        assertThatThrownBy(() -> new RepairScope(lines, RepairScope.Spillover.STRICT))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Line numbers begin at 1");

        assertThat(scope.lines().get(0)).isFalse();
        scope.lines().clear(1);
        assertThat(scope.lines().get(1)).isTrue();
    }

    private static Layout layout(String source) {
        return new Layout(Texts.model(source), Configuration.defaults().resolved(120));
    }

    private static RepairScope selection(int line, RepairScope.Spillover spillover) {
        BitSet selected = new BitSet();
        selected.set(line);
        return new RepairScope(selected, spillover);
    }

    private static ScopedEdits.Impact impact(ScopedEdits scope, Layout layout, Edit edit) {
        Violation violation = Violation.repairable(layout, "test", edit.start(), edit.end(), "test", List.of(edit));
        return scope.impact(layout, violation);
    }
}
