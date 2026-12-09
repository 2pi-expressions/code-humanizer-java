// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.engine.rules.LongLines;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The line measures of one file, for the code statistics: each non-blank line's length and its floor under guideline 5.
 * Physical lengths include exempt lines.
 *
 * @param name the file's name, as the caller reports it
 * @param lines the measures of the file's non-blank lines, in order
 */
public record FileStatistics(String name, List<Line> lines) {

    /**
     * The measures of one non-blank line.
     *
     * @param number
     *     the line's number, from 1
     *
     * @param length
     *     its length in columns, with tabs expanded
     *
     * @param floor
     *     the width below which the line cannot get without changing its content. For code, the widest line that
     *     breaking every candidate of guideline 5 would leave, counting code only. For a comment line, its indentation
     *     and leader, such as {@code * } or {@code // }, and its longest unit that cannot be broken. For a line of a
     *     text block or of a {@code <pre>} section of a comment, its length.
     *
     * @param code
     *     whether the line holds code
     *
     * @param exemption
     *     why the line is outside the rule at every limit, or null
     */
    public record Line(int number, int length, int floor, boolean code, String exemption) {

        /**
         * A line without an unconditional exemption.
         *
         * @param number the line's one-based number
         * @param length the line's physical length
         * @param floor the shortest length the line can reach, as the record describes it
         * @param code whether the line holds code
         */
        public Line(int number, int length, int floor, boolean code) {
            this(number, length, floor, code, null);
        }

        /**
         * Whether the rule reports this line as too long at the given limit.
         *
         * @param limit the maximum line length
         *
         * @return whether the line is longer than the limit and subject to it
         */
        public boolean exceeds(int limit) {
            return length > limit && subjectToLimit(limit);
        }

        /**
         * Whether this line contributes its physical width to the rule's distribution.
         *
         * @param limit the maximum line length
         *
         * @return whether the rule applies to this line at that limit
         */
        public boolean subjectToLimit(int limit) {
            return exemption == null && (code || LongLines.commentSubjectToLimit(floor, limit));
        }

        /**
         * The width that counts for the automatic limit: a code line's length, and any other line's floor, so that
         * prose in comments, which can be rewrapped, does not set the limit.
         *
         * @return the measure
         */
        public int measure() {
            return code ? length : floor;
        }
    }

    /**
     * A Javadoc or comment tag kept together with its first argument, such as {@code {@link Foo#bar(int, String)}}.
     */
    private static final Pattern TAG_WITH_ARGUMENT = Pattern.compile(
        "\\{@(link|linkplain|value|see|code|literal)\\s+[^\\s(}]+(\\([^)]*\\))?"
        + "|@(param|throws|exception|see|since|serialField)\\s+[^\\s(]+(\\([^)]*\\))?"
    );

    /**
     * The leader of a comment line: the comment's opening, or the asterisk of a continued block comment.
     */
    private static final Pattern LEADER = Pattern.compile("^(///?\\s?|/\\*\\*?\\s?|\\*(?!/)\\s?)");

    /**
     * Copies the measures.
     *
     * @param name the file's name
     * @param lines the measures
     */
    public FileStatistics {
        lines = List.copyOf(lines);
    }

    /**
     * Measures a file.
     *
     * @param name the file's name, as the caller reports it
     * @param layout the file's layout
     *
     * @return its measures
     */
    public static FileStatistics of(String name, Layout layout) {
        int[] floors = LongLines.floors(layout);
        int[] fixed = nonCodeFloors(layout);
        List<Line> lines = new ArrayList<>();
        List<Layout.Line> all = layout.lines();
        String text = layout.text();
        List<int[]> unformatted = Engine.unformatted(layout);
        for (int i = 0; i < all.size(); i++) {
            Layout.Line line = all.get(i);
            if (text.substring(line.start(), line.contentEnd()).isBlank()) {
                continue;
            }
            int length = layout.length(line);
            boolean code = fixed[i] < 0;
            String exemption = LongLines.fixedExemption(layout, line);
            if (Engine.touches(unformatted, line.start(), line.contentEnd())) {
                exemption = "formatter disabled";
            } else if (exemption == null && !code && fixed[i] >= length) {
                exemption = "unbreakable comment or preformatted content";
            }
            lines.add(new Line(line.number(), length, code ? Math.min(length, floors[i]) : fixed[i], code, exemption));
        }
        return new FileStatistics(name, lines);
    }

    /**
     * The floor of each line without code, or -1 for a line with code. A comment line's floor is its indentation and
     * leader with its longest unit that cannot be broken. A line whose content cannot change at all is its own floor:
     * a line of a text block, a line of a {@code <pre>} section or of a Markdown code fence in a comment, and a comment
     * line that begins with {@code $ }, the conventional prompt of a shell command meant to be copied.
     *
     * @param layout a file's layout
     *
     * @return the floors, in the order of {@link Layout#lines()}
     */
    public static int[] nonCodeFloors(Layout layout) {
        List<Layout.Line> all = layout.lines();
        int[] floors = new int[all.size()];
        String text = layout.text();
        boolean pre = false;
        boolean fence = false;
        for (int i = 0; i < all.size(); i++) {
            Layout.Line line = all.get(i);
            if (line.hasCode() && !line.insideToken()) {
                floors[i] = -1;
                continue;
            }
            int length = layout.length(line);
            String content = text.substring(line.start(), line.contentEnd());
            if (!inComment(layout, line)) {
                floors[i] = length;
                continue;
            }
            String body = body(line, content);
            boolean opens = content.contains("<pre>");
            boolean closes = content.contains("</pre>");
            boolean fenceLine = body.startsWith("```") || body.startsWith("~~~");
            boolean fixed = pre || fence || fenceLine || opens && !closes || body.startsWith("$ ");
            floors[i] = fixed ? length : commentFloor(layout, line, content);
            pre = pre ? !closes : opens && !closes;
            fence = fenceLine != fence;
        }
        return floors;
    }

    /**
     * A comment line's text after its indentation and leader.
     *
     * @param line the line
     * @param content the line's text
     *
     * @return the text after the leader, stripped
     */
    private static String body(Layout.Line line, String content) {
        String rest = content.substring(line.indentation().length());
        Matcher leader = LEADER.matcher(rest);
        return rest.substring(leader.find() ? leader.end() : 0).strip();
    }

    /**
     * Whether a line without code lies in a comment: it starts inside one, or holds only comments.
     *
     * @param layout the file's layout
     * @param line a line without code
     *
     * @return whether it is a comment line
     */
    private static boolean inComment(Layout layout, Layout.Line line) {
        int at = line.start() + line.indentation().length();
        if (at >= line.contentEnd()) {
            return false;
        }
        return layout.model().tokenAt(at).kind().isComment();
    }

    /**
     * The floor of a comment line: its indentation and leader, and its longest unit that cannot be broken: a word, or
     * a tag with its first argument, which stay together.
     *
     * @param layout the file's layout
     * @param line the comment line
     * @param content the line's text
     *
     * @return the floor in columns
     */
    static int commentFloor(Layout layout, Layout.Line line, String content) {
        String indentation = line.indentation();
        String rest = content.substring(indentation.length());
        Matcher leader = LEADER.matcher(rest);
        int leaderLength = leader.find() ? leader.end() : 0;
        String body = rest.substring(leaderLength).replaceFirst("\\s*\\*/\\s*$", "");
        int longest = 0;
        Matcher tag = TAG_WITH_ARGUMENT.matcher(body);
        StringBuilder words = new StringBuilder();
        int from = 0;
        while (tag.find()) {
            longest = Math.max(longest, tag.group().length());
            words.append(body, from, tag.start()).append(' ');
            from = tag.end();
        }
        words.append(body.substring(from));
        for (String word : words.toString().split("\\s+")) {
            longest = Math.max(longest, word.length());
        }
        return layout.width(indentation) + leaderLength + longest;
    }

    /**
     * The lengths of the non-blank lines, sorted.
     *
     * @return the sorted lengths
     */
    public int[] sortedLengths() {
        int[] lengths = lines.stream().mapToInt(Line::length).toArray();
        Arrays.sort(lengths);
        return lengths;
    }
}
