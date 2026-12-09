// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import com.twopiexpressions.humanizer.java.conformance.source.TextLine;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult.LineRange;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Invariant I9: outside the regions a repair reports, its output is its input.
 */
public final class Confinement {

    /**
     * A run of input lines outside the reported regions, which the output must keep.
     *
     * @param from the first line's index
     * @param to the index after the last line
     */
    private record Segment(int from, int to) {

        /**
         * The number of lines.
         *
         * @return the count
         */
        int length() {
            return to - from;
        }
    }

    /**
     * Not instantiable: static members only.
     */
    private Confinement() {
        // Static methods only.
    }

    /**
     * Why an output changes its input outside the reported regions, if it does. The output must consist of the
     * input's lines outside the regions, with their line endings, in order, with any lines in place of each region.
     *
     * @param input the input
     * @param output the output
     * @param regions the reported regions
     */
    public static Optional<String> violation(String input, String output, List<LineRange> regions) {
        List<String> before = lines(input);
        List<String> after = lines(output);
        List<LineRange> sorted = regions.stream().sorted(Comparator.comparingInt(LineRange::first)).toList();
        int previousLast = 0;

        for (LineRange region : sorted) {
            if (region.first() <= previousLast || region.last() > before.size()) {
                String range = region.first() + "-" + region.last();
                return Optional.of("Invalid region " + range + " in a file of " + before.size() + " lines");
            }
            previousLast = region.last();
        }
        List<Segment> segments = new ArrayList<>();
        int start = 0;

        for (LineRange region : sorted) {
            segments.add(new Segment(start, region.first() - 1));
            start = region.last();
        }
        segments.add(new Segment(start, before.size()));

        if (segments.size() == 1) {
            return before.equals(after) ? Optional.empty() : Optional.of(at(before, after, 0, 0));
        }
        Segment head = segments.getFirst();
        Segment tail = segments.getLast();
        int tailStart = after.size() - tail.length();

        if (!matches(before, head, after, 0)) {
            return Optional.of(at(before, after, head.from(), 0));
        }
        int cursor = head.length();

        for (Segment segment : segments.subList(1, segments.size() - 1)) {
            int position = find(before, segment, after, cursor, tailStart);

            if (position < 0) {
                return Optional.of(
                    "The output differs outside the reported regions at input line " + (segment.from() + 1)
                );
            }
            cursor = position + segment.length();
        }
        if (tailStart < cursor) {
            return Optional.of("The output differs outside the reported regions at input line " + (tail.from() + 1));
        }
        if (!matches(before, tail, after, tailStart)) {
            return Optional.of(at(before, after, tail.from(), tailStart));
        }
        return Optional.empty();
    }

    /**
     * Whether the output holds a segment's lines at a position.
     *
     * @param before the input's lines
     * @param segment the segment
     * @param after the output's lines
     * @param position where in the output
     *
     * @return whether they match
     */
    private static boolean matches(List<String> before, Segment segment, List<String> after, int position) {
        // Invariant: The callers pass 0, a cursor that only advances, or a tail start that violation() has checked is
        // not before the cursor. A negative position would need its own refusal.
        assert position >= 0 : "A segment is matched at a position in the output";
        if (position + segment.length() > after.size()) {
            return false;
        }
        return before.subList(segment.from(), segment.to()).equals(
            after.subList(position, position + segment.length())
        );
    }

    /**
     * Where the output holds a segment's lines, from a position on.
     *
     * @param before the input's lines
     * @param segment the segment
     * @param after the output's lines
     * @param from the first position to try
     * @param limit the position past which the segment cannot start
     *
     * @return the position, or -1
     */
    private static int find(List<String> before, Segment segment, List<String> after, int from, int limit) {
        for (int position = from; position + segment.length() <= limit; position++) {
            if (matches(before, segment, after, position)) {
                return position;
            }
        }
        return -1;
    }

    /**
     * The message for the first line that differs from a position on.
     *
     * @param before the input's lines
     * @param after the output's lines
     * @param from the input line to start at
     * @param position the matching output line
     *
     * @return the message
     */
    private static String at(List<String> before, List<String> after, int from, int position) {
        int line = from;

        while (
            line < before.size() && position + line - from < after.size() && before.get(line).equals(
                after.get(position + line - from)
            )
        ) {
            line++;
        }
        return "The output differs outside the reported regions at input line " + (line + 1);
    }

    /**
     * A text's lines, with their terminators.
     *
     * @param text the text
     *
     * @return the lines
     */
    private static List<String> lines(String text) {
        List<String> lines = new ArrayList<>();

        for (TextLine line : TextLine.split(text)) {
            lines.add(text.substring(line.start(), line.end()));
        }
        return lines;
    }
}
