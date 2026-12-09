// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.syntax.Edit;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;

/**
 * Tracks which original lines own the text edited by successive repair passes.
 */
final class ScopedEdits {

    private final BitSet active;
    private final RepairScope.Spillover spillover;
    private int[] origins;

    ScopedEdits(Layout layout, RepairScope scope) {
        active = scope.lines();
        spillover = scope.spillover();
        origins = new int[layout.text().length() + 1];
        for (Layout.Line line : layout.lines()) {
            Arrays.fill(origins, line.start(), line.end(), line.number());
        }
        origins[origins.length - 1] = layout.lines().size();
    }

    /**
     * Describes an atomic rule repair and the extra original lines it would change.
     *
     * @param relevant whether the finding or its repair touches a selected line
     * @param allowed whether the spillover policy permits the repair
     * @param cost the number of unselected original lines the repair would change
     */
    record Impact(boolean relevant, boolean allowed, int cost) {
    }

    Impact impact(Layout layout, Violation violation) {
        Finding finding = violation.finding();
        BitSet affected = new BitSet();
        for (Edit edit : violation.repair()) {
            affected.or(footprint(layout, edit));
        }
        boolean relevant = (
            affected.intersects(active)
            || lines(layout, finding.start(), finding.end()).intersects(active)
        );
        affected.andNot(active);
        int cost = affected.cardinality();
        return new Impact(relevant, cost == 0 || spillover == RepairScope.Spillover.MINIMAL, cost);
    }

    private BitSet footprint(Layout layout, Edit edit) {
        int start = edit.start();
        int end = edit.end();
        Layout.Line first = lineAt(layout, start);
        if (start == end && start == first.start() && start > 0 && endsLine(edit.replacement())) {
            // Inserting complete lines at this boundary preserves the line on the right.
            int left = origins[start - 1];
            if (active.get(left) && !active.get(origins[start])) {
                return originalLine(left);
            }
        }
        BitSet affected = lines(layout, start, end);
        if (end > start && end < layout.text().length() && end == layout.lineOf(end).start()) {
            boolean preservesNextLine = (
                endsLine(edit.replacement())
                || edit.replacement().isEmpty() && start == first.start()
            );
            if (!preservesNextLine) {
                affected.or(lines(layout, end, end));
            }
        }
        return affected;
    }

    private static boolean endsLine(String text) {
        return text.endsWith("\n") || text.endsWith("\r");
    }

    private static BitSet originalLine(int line) {
        BitSet result = new BitSet();
        result.set(line);
        return result;
    }

    private BitSet lines(Layout layout, int start, int end) {
        Layout.Line first = lineAt(layout, start);
        Layout.Line last = lineAt(layout, end > start ? end - 1 : start);
        BitSet result = new BitSet();
        for (int offset = first.start(); offset < last.end(); offset++) {
            result.set(origins[offset]);
        }
        if (last.start() == last.end()) {
            result.set(origins[last.start()]);
        }
        return result;
    }

    private static Layout.Line lineAt(Layout layout, int offset) {
        return offset == layout.text().length() ? layout.line(layout.lines().size()) : layout.lineOf(offset);
    }

    /**
     * Moves unchanged characters and assigns inserted characters to one of the lines the edit changes.
     *
     * @param layout the layout the edits apply to
     * @param edits the edits one repair pass applied
     * @param newLength the length of the text after the edits
     */
    void advance(Layout layout, List<Edit> edits, int newLength) {
        int[] next = new int[newLength + 1];
        int oldStart = 0;
        int newStart = 0;
        BitSet added = new BitSet();
        List<Edit> ordered = (
            edits.stream().sorted(Comparator.comparingInt(Edit::start).thenComparingInt(Edit::end))
            .toList()
        );
        for (Edit edit : ordered) {
            int unchanged = edit.start() - oldStart;
            System.arraycopy(origins, oldStart, next, newStart, unchanged);
            newStart += unchanged;
            BitSet affected = footprint(layout, edit);
            added.or(affected);
            int replacementEnd = newStart + edit.replacement().length();
            Arrays.fill(next, newStart, replacementEnd, affected.nextSetBit(1));
            newStart = replacementEnd;
            oldStart = edit.end();
        }
        System.arraycopy(origins, oldStart, next, newStart, origins.length - oldStart);
        active.or(added);
        origins = next;
    }
}
