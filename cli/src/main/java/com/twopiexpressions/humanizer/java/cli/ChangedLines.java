// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;

/**
 * Physical source line comparison and the measurements used by full-file promotion.
 */
final class ChangedLines {

    private ChangedLines() {
    }

    /**
     * Treats LF, CRLF, and CR as physical separators and compares the content of each line.
     *
     * @param before the baseline text
     * @param after the working text whose lines are reported
     *
     * @return the one-based numbers of the working text's lines that are not unchanged baseline lines
     */
    static BitSet compare(String before, String after) {
        List<String> oldLines = before.lines().toList();
        List<String> newLines = after.lines().toList();
        BitSet changed = new BitSet();
        changed.set(1, newLines.size() + 1);
        markMatches(oldLines, 0, oldLines.size(), newLines, 0, newLines.size(), changed);
        if (!newLines.isEmpty() && endsWithTerminator(before) != endsWithTerminator(after)) {
            changed.set(newLines.size());
        }
        return changed;
    }

    private static boolean endsWithTerminator(String text) {
        return text.endsWith("\n") || text.endsWith("\r");
    }

    /**
     * Finds unchanged lines in order using linear-space longest common subsequence.
     *
     * @param before the baseline lines
     * @param start the first baseline index in the compared range
     * @param end the baseline index after the compared range
     * @param after the working lines
     * @param from the first working index in the compared range
     * @param to the working index after the compared range
     * @param changed one-based working line numbers; matched lines are cleared
     */
    private static void markMatches(
        List<String> before, int start, int end, List<String> after, int from, int to, BitSet changed
    ) {
        while (start < end && from < to && before.get(start).equals(after.get(from))) {
            changed.clear(++from);
            start++;
        }
        while (start < end && from < to && before.get(end - 1).equals(after.get(to - 1))) {
            changed.clear(to--);
            end--;
        }
        if (start >= end || from >= to) {
            return;
        }
        if (end - start == 1) {
            int match = after.subList(from, to).indexOf(before.get(start));
            if (match >= 0) {
                changed.clear(from + match + 1);
            }
            return;
        }
        if (java.util.Collections.disjoint(new HashSet<>(before.subList(start, end)), after.subList(from, to))) {
            return;
        }
        int middle = (start + end) >>> 1;
        int split = split(before, start, middle, end, after, from, to);
        markMatches(before, start, middle, after, from, split, changed);
        markMatches(before, middle, end, after, split, to, changed);
    }

    private static int split(
        List<String> before, int start, int middle, int end, List<String> after, int from, int to
    ) {
        int[] left = lengths(before, start, middle, after, from, to, false);
        int[] right = lengths(before, middle, end, after, from, to, true);
        int best = -1;
        int split = 0;
        for (int offset = 0; offset <= to - from; offset++) {
            int matches = left[offset] + right[to - from - offset];
            if (matches > best) {
                best = matches;
                split = offset;
            }
        }
        return from + split;
    }

    private static int[] lengths(
        List<String> before, int start, int end, List<String> after, int from, int to, boolean reverse
    ) {
        int[] lengths = new int[to - from + 1];
        for (int i = 0; i < end - start; i++) {
            String line = before.get(reverse ? end - i - 1 : start + i);
            int diagonal = 0;
            for (int j = 1; j < lengths.length; j++) {
                int previous = lengths[j];
                lengths[j] = (
                    line.equals(after.get(reverse ? to - j : from + j - 1))
                    ? diagonal + 1 : Math.max(previous, lengths[j - 1])
                );
                diagonal = previous;
            }
        }
        return lengths;
    }

    /**
     * The number of eligible lines, changed eligible lines, and lengths of unchanged runs.
     *
     * @param total eligible lines: non-blank lines from the package declaration on
     * @param modified eligible lines that changed
     * @param runs lengths of the runs of unchanged eligible lines, in ascending order
     */
    record Size(int total, int modified, List<Integer> runs) {
    }

    static Size measure(Layout layout, BitSet changed) {
        SourceModel model = layout.model();
        int first = 1;
        if (model.unit().getPackageName() != null) {
            Token keyword = model.previousSignificant(model.firstToken(model.unit().getPackageName()));
            first = layout.lineOf(keyword).number();
        }
        int total = 0;
        int modified = 0;
        int run = 0;
        List<Integer> runs = new ArrayList<>();
        for (Layout.Line line : layout.lines()) {
            boolean eligible = (
                line.number() >= first
                && !layout.text().substring(line.start(), line.contentEnd()).isBlank()
            );
            boolean selected = changed.get(line.number());
            if (eligible) {
                total++;
                if (selected) {
                    modified++;
                }
            }
            if (eligible && !selected) {
                run++;
            } else if (run > 0) {
                runs.add(run);
                run = 0;
            }
        }
        if (run > 0) {
            runs.add(run);
        }
        runs.sort(Integer::compareTo);
        return new Size(total, modified, runs);
    }
}
