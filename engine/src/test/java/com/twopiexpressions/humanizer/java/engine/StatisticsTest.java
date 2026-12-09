// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class StatisticsTest {

    @Test
    void measuresEachNonBlankLinesLengthAndFloor() {
        String text = (
            "class T {\n" +
            "\n" +
            "    void m() {\n" +
            "        run(alpha, beta, gamma);\n" +
            "        String s = \"a long literal\"; // note\n" +
            "    }\n" +
            "}\n"
        );

        FileStatistics file = FileStatistics.of("T.java", Texts.layout(text));

        assertThat(file.lines()).extracting(FileStatistics.Line::number).containsExactly(1, 3, 4, 5, 6, 7);
        assertThat(file.lines().get(2)).isEqualTo(new FileStatistics.Line(4, 32, 18, true));
        assertThat(file.lines().get(3)).isEqualTo(new FileStatistics.Line(5, 44, 28, true));
    }

    @Test
    void measuresACommentLineByItsLongestUnbreakableUnit() {
        String text = (
            "class T {\n" +
            "    /**\n" +
            "     * See {@linkplain Foo#bar(int, String) the bar method} and words that wrap freely.\n" +
            "     * <pre>\n" +
            "     *   a very long example line that cannot be rewrapped\n" +
            "     * </pre>\n" +
            "     */\n" +
            "    int x;\n" +
            "}\n"
        );

        FileStatistics file = FileStatistics.of("T.java", Texts.layout(text));

        assertThat(file.lines().get(2)).isEqualTo(
            new FileStatistics.Line(3, 87, 7 + "{@linkplain Foo#bar(int, String)".length(), false)
        );
        assertThat(file.lines().get(4).floor()).isEqualTo(file.lines().get(4).length());
        assertThat(file.lines().get(4).exceeds(40)).isFalse();
    }

    @Test
    void distinguishesBreakableProseFromFencesShellCommandsAndTextBlocks() throws IOException {
        Path source = Path.of(
            System.getProperty("humanizer.repoRoot"), "samples/input/line-floor-boundaries/DocumentationFloors.java"
        );
        String text = Files.readString(source);
        Layout layout = Texts.layout(text);
        FileStatistics file = FileStatistics.of(source.getFileName().toString(), layout);
        int limit = 48;

        for (String content : List.of("A short note", "sample text", "freely wrappable")) {
            FileStatistics.Line line = lineContaining(layout, file, content);
            assertThat(line.subjectToLimit(limit)).as(content).isTrue();
            assertThat(line.exceeds(limit)).as(content).isTrue();
        }
        for (
            String content : List.of("$ java", "command with a long", "alternate fence remains", "a text block line")
        ) {
            FileStatistics.Line line = lineContaining(layout, file, content);
            assertThat(line.floor()).as(content).isEqualTo(line.length());
            assertThat(line.exceeds(limit)).as(content).isFalse();
        }
        assertThat(lineContaining(layout, file, "void launch").exceeds(limit)).isFalse();
        FileStatistics.Line indivisible = lineContaining(layout, file, "MANUAL_CALIBRATION");
        assertThat(indivisible.exemption()).isNull();
        assertThat(indivisible.subjectToLimit(limit)).isFalse();
        assertThat(indivisible.exceeds(limit)).isFalse();

        assertThat(CodeStatistics.of(List.of(file)).report("Comment widths", 0, limit, true))
        .contains("comment's indivisible content exceeds the limit");
    }

    private static FileStatistics.Line lineContaining(Layout layout, FileStatistics file, String text) {
        int number = layout.model().line(layout.text().indexOf(text));
        return file.lines().stream().filter(line -> line.number() == number).findFirst().orElseThrow();
    }

    @Test
    void letsCodeLinesAndNotCommentProseChooseTheAutomaticLimit() {
        List<FileStatistics.Line> lines = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            lines.add(new FileStatistics.Line(i + 1, 40 + i % 70, 40 + i % 70, true));
            lines.add(new FileStatistics.Line(i + 1001, 150, 30, false));
        }

        assertThat(CodeStatistics.of(List.of(new FileStatistics("A.java", lines))).automaticLimit()).isEqualTo(120);
    }

    @Test
    void countsLinesOverTheCommonLimitsAndTakesPercentiles() {
        CodeStatistics statistics = CodeStatistics.of(List.of(file("A.java", 10, 20, 30, 40, 85, 125, 170)));

        assertThat(statistics.lines()).isEqualTo(7);
        assertThat(statistics.exceeding(80)).isEqualTo(3);
        assertThat(statistics.exceeding(120)).isEqualTo(2);
        assertThat(statistics.exceeding(160)).isEqualTo(1);
        assertThat(statistics.percentile(0.5)).isEqualTo(40);
        assertThat(statistics.percentile(1.0)).isEqualTo(170);
    }

    @Test
    void findsLinesFarLongerThanTheRestOfTheirFile() {
        int[] lengths = new int[40];
        for (int i = 0; i < lengths.length; i++) {
            lengths[i] = 30 + i % 10;
        }
        lengths[17] = 95;
        lengths[23] = 75;

        CodeStatistics statistics = CodeStatistics.of(List.of(file("A.java", lengths)));

        assertThat(statistics.outliers()).containsExactly(new CodeStatistics.Outlier("A.java", 18, 95));
    }

    @Test
    void takesTheShortestFeasibleLimitFromTheLargestFloor() {
        FileStatistics a = new FileStatistics(
            "A.java", List.of(new FileStatistics.Line(1, 150, 90, true), new FileStatistics.Line(2, 200, 50, false))
        );
        FileStatistics b = new FileStatistics("B.java", List.of(new FileStatistics.Line(7, 110, 104, true)));

        assertThat(CodeStatistics.of(List.of(a, b)).shortestFeasibleLimit()).isEqualTo(
            new CodeStatistics.Feasible(104, "B.java", 7)
        );
    }

    @Test
    void choosesTheSmallestCommonLimitThatNearlyAllLinesFit() {
        int[] lengths = new int[2000];
        for (int i = 0; i < lengths.length; i++) {
            lengths[i] = 40 + i % 70;
        }
        lengths[5] = 118;
        lengths[6] = 131;

        assertThat(CodeStatistics.of(List.of(file("A.java", lengths))).automaticLimit()).isEqualTo(120);
    }

    @Test
    void roundsUpWhenNoCommonLimitIsEnough() {
        int[] lengths = new int[100];
        for (int i = 0; i < lengths.length; i++) {
            lengths[i] = 150 + i % 23;
        }

        assertThat(CodeStatistics.of(List.of(file("A.java", lengths))).automaticLimit()).isEqualTo(180);
    }

    @Test
    void usesProjectWidthsToExcludeOutliersFromShortFiles() {
        int[] normalFile = new int[24];
        Arrays.fill(normalFile, 90);
        normalFile[23] = 180;
        CodeStatistics statistics = CodeStatistics.of(
            List.of(file("Typical.java", normalFile), file("Short.java", 210))
        );

        assertThat(statistics.automaticLimit()).isEqualTo(120);
        assertThat(statistics.percentile(1)).isEqualTo(210);
    }

    @Test
    void reportsInMarkdown() {
        String report = CodeStatistics.of(List.of(file("A.java", 10, 130))).report("Line lengths");

        assertThat(report).startsWith("# Line lengths\n\n1 file analyzed, 0 declined, 1 selected.").contains(
            "| 120 | 1 | 50.00% |"
        ).contains(
            "Automatic limit: 132."
        );
    }

    @Test
    void reportsEmptyInputsAndOrdersEqualWidthExemptLinesBySource() {
        CodeStatistics empty = CodeStatistics.of(List.of());
        assertThat(empty.lines()).isZero();
        assertThat(empty.percentile(0.99)).isZero();
        assertThat(empty.automaticLimit()).isEqualTo(120);
        assertThat(empty.shortestFeasibleLimit()).isEqualTo(new CodeStatistics.Feasible(0, null, 0));
        assertThat(empty.report("Empty")).contains("0 files analyzed, 0 declined, 0 selected", "| 0 | 0 | 0 | 0 | 0 |");

        CodeStatistics multiple = CodeStatistics.of(List.of(file("B.java", 130), file("A.java", 130, 130)));
        assertThat(multiple.report("Exempt", 0, 120, false)).containsSubsequence(
            "The line-length rule is disabled.",
            "| `A.java:1` | 130 | line-length rule disabled |",
            "| `A.java:2` | 130 | line-length rule disabled |",
            "| `B.java:1` | 130 | line-length rule disabled |"
        );
        assertThat(multiple.report("Exempt", 0, 120, false, CodeStatistics.Format.TEXT)).containsSubsequence(
            "The line-length rule is disabled.",
            "A.java:1  130 columns (line-length rule disabled)",
            "A.java:2  130 columns (line-length rule disabled)",
            "B.java:1  130 columns (line-length rule disabled)"
        );
    }

    @Test
    void showsExemptPhysicalLinesWithoutRaisingTheFeasibleLimit() {
        String text = (
            "class T {\n    String json = \"\"\"\n" + " ".repeat(8) + "x".repeat(298)
            + "\n        \"\"\";\n    // @formatter:off\n    String ignored = \"" + "x".repeat(200)
            + "\";\n    // @formatter:on\n}\n"
        );
        var layout = Texts.layout(text);
        var file = FileStatistics.of("T.java", layout);
        var stats = CodeStatistics.of(List.of(file));
        assertThat(stats.percentile(1)).isEqualTo(306);
        assertThat(stats.shortestFeasibleLimit().limit()).isLessThan(120);
        assertThat(stats.automaticLimit()).isEqualTo(80);

        assertThat(stats.report("Line lengths", 1, 120, true))
        .contains(
                "1 file analyzed, 1 declined, 2 selected",
                "0 over the limit",
                "`T.java:3` | 306 | inside a Java text block",
                "formatter disabled"
        );

        assertThat(stats.report("Line lengths", 1, 120, true, CodeStatistics.Format.TEXT))
        .contains("T.java:3  306 columns (inside a Java text block)", "Physical outliers:")
        .doesNotContain("| Median |", "`T.java");

        assertThat(Rules.engine(layout.config()).check(layout.model())).noneMatch(
            finding -> finding.rule().equals("line-length")
        );
    }

    private static FileStatistics file(String name, int... lengths) {
        List<FileStatistics.Line> lines = new ArrayList<>();
        for (int i = 0; i < lengths.length; i++) {
            lines.add(new FileStatistics.Line(i + 1, lengths[i], lengths[i], true));
        }
        return new FileStatistics(name, lines);
    }
}
