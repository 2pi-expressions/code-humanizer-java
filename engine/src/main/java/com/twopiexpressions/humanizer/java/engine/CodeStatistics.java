// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * How a code base uses line length, so that a limit can be chosen with evidence rather than by habit (the formatting
 * contract's code statistics). It reports the distribution of line lengths, the lines over each common limit, the
 * outliers, the shortest feasible limit, and the limit that {@code auto} chooses.
 */
public final class CodeStatistics {

    /**
     * The common limits that the statistics count lines over, and from which {@code auto} chooses.
     */
    public static final List<Integer> COMMON_LIMITS = List.of(80, 120, 132, 160);

    /**
     * The share of non-outlier lines that the automatic limit lets fit.
     */
    static final double AUTOMATIC_SHARE = 0.999;

    /**
     * Fewer non-blank lines than this give a file no fence of its own.
     */
    static final int FENCE_MINIMUM_LINES = 20;

    /**
     * No line this long or shorter is an outlier.
     */
    static final int OUTLIER_MINIMUM_LENGTH = 80;

    /**
     * Human-readable representations of the same statistics.
     */
    public enum Format {
        TEXT,
        MARKDOWN,
    }

    private final List<FileStatistics> files;
    private final int[] lengths;
    private final List<Outlier> outliers;

    /**
     * A line exceptionally long compared with the rest of its file or with the whole code base.
     *
     * @param file the file's name
     * @param line the line's number
     * @param length its length
     */
    public record Outlier(String file, int line, int length) {
    }

    /**
     * Where the shortest feasible limit comes from.
     *
     * @param limit the limit: the largest floor of any code line
     * @param file the file of a line with that floor, or {@code null} when there is no code
     * @param line that line's number, or 0
     */
    public record Feasible(int limit, String file, int line) {
    }

    /**
     * Aggregates the measures of files; {@link #of} is the way to make one.
     *
     * @param files the files' measures
     */
    private CodeStatistics(List<FileStatistics> files) {
        this.files = List.copyOf(files);
        this.lengths = files.stream().flatMap(file -> file.lines().stream()).mapToInt(
            FileStatistics.Line::length
        ).sorted().toArray();
        this.outliers = findOutliers();
    }

    /**
     * Gathers the statistics of files.
     *
     * @param files the files' measures
     *
     * @return the code base's statistics
     */
    public static CodeStatistics of(List<FileStatistics> files) {
        return new CodeStatistics(files);
    }

    /**
     * The number of non-blank lines.
     *
     * @return the line count
     */
    public int lines() {
        return lengths.length;
    }

    /**
     * A percentile of the lengths of non-blank lines, by nearest rank.
     *
     * @param fraction the fraction, from 0 to 1
     *
     * @return the length at that rank, or 0 when there are no lines
     */
    public int percentile(double fraction) {
        return percentile(lengths, fraction);
    }

    /**
     * The number of lines longer than a limit.
     *
     * @param limit the limit
     *
     * @return how many lines exceed it
     */
    public long exceeding(int limit) {
        int index = upperBound(lengths, limit);
        return lengths.length - index;
    }

    /**
     * The lines exceptionally long compared with the rest of their file, or with the whole code base. A line is an
     * outlier when it is longer than 80 columns and beyond the far-out fence of its file or of the code base: the
     * third quartile plus three times the interquartile range. A file with fewer than 20 non-blank lines has no fence
     * of its own.
     *
     * @return the outliers, longest first
     */
    public List<Outlier> outliers() {
        return outliers;
    }

    /**
     * An estimate of the shortest feasible limit: the largest floor of any non-exempt code line.
     *
     * @return the limit and where it comes from
     */
    public Feasible shortestFeasibleLimit() {
        Feasible feasible = new Feasible(0, null, 0);
        for (FileStatistics file : files) {
            for (FileStatistics.Line line : file.lines()) {
                if (line.code() && line.exemption() == null && line.floor() > feasible.limit()) {
                    feasible = new Feasible(line.floor(), file.name(), line.number());
                }
            }
        }
        return feasible;
    }

    /**
     * The limit that {@code auto} chooses: the smallest common limit that 99.9% of the lines that are not outliers
     * already fit, or, when none does, that share's length rounded up to a multiple of 10. Code lines count with their
     * length; comment lines count only with their floor, because their prose can be rewrapped while their long tag
     * references cannot. Lines that the limit leaves too long are then reported, and repaired where guideline 5 can.
     *
     * @return the automatic limit
     */
    public int automaticLimit() {
        int[] kept = withoutOutliers();
        if (kept.length == 0) {
            return 120;
        }
        int share = percentile(kept, AUTOMATIC_SHARE);
        for (int limit : COMMON_LIMITS) {
            if (share <= limit) {
                return limit;
            }
        }
        return (share + 9) / 10 * 10;
    }

    /**
     * A Markdown report of the statistics.
     *
     * @param title the report's title
     *
     * @return the report
     */
    public String report(String title) {
        return report(title, 0, automaticLimit(), true);
    }

    /**
     * Renders the Markdown report at the effective limit.
     *
     * @param title the report's title
     * @param declined the number of files that could not be analyzed
     * @param limit the effective line-length limit
     * @param lineLengthEnabled whether the line-length rule is enabled
     *
     * @return the report
     */
    public String report(String title, int declined, int limit, boolean lineLengthEnabled) {
        return report(title, declined, limit, lineLengthEnabled, Format.MARKDOWN);
    }

    /**
     * Reports physical widths and the line-length rule's scope at the effective limit.
     *
     * @param title the report's title
     * @param declined the number of files that could not be analyzed
     * @param limit the effective line-length limit
     * @param lineLengthEnabled whether the line-length rule is enabled
     * @param format the presentation to use
     *
     * @return the report
     */
    public String report(String title, int declined, int limit, boolean lineLengthEnabled, Format format) {
        boolean markdown = format == Format.MARKDOWN;
        StringBuilder report = new StringBuilder();
        appendHeading(report, title, declined, markdown);
        appendPhysicalWidths(report, markdown);
        appendRuleScope(report, limit, lineLengthEnabled, markdown);
        appendAutomaticLimit(report);
        appendExemptLines(report, limit, lineLengthEnabled, markdown);
        appendOutliers(report, markdown);
        return report.toString();
    }

    /**
     * Appends the report's title and how many files were analyzed, declined, and selected.
     *
     * @param report the report being written
     * @param title the report's title
     * @param declined the number of files that could not be analyzed
     * @param markdown whether to write Markdown rather than plain text
     */
    private void appendHeading(StringBuilder report, String title, int declined, boolean markdown) {
        if (markdown) {
            report.append("# ");
        }
        report.append(title).append("\n\n");
        report.append(String.format(
            Locale.ROOT,
            "%,d %s analyzed, %,d declined, %,d selected.%n%n",
            files.size(),
            files.size() == 1 ? "file" : "files",
            declined,
            files.size() + declined
        ));
    }

    /**
     * Appends the physical-widths section: percentiles of every non-blank line, and how many lines each common limit
     * leaves too long.
     *
     * @param report the report being written
     * @param markdown whether to write Markdown rather than plain text
     */
    private void appendPhysicalWidths(StringBuilder report, boolean markdown) {
        report.append(
            String.format(Locale.ROOT, "%sPhysical widths (%,d non-blank lines)%n%n", section(markdown), lines())
        );
        appendPercentiles(report, lengths, markdown);
        report.append(
            markdown ? "| Limit | Lines over it | Share |\n|--:|--:|--:|\n"
            : "Limit   Lines over it    Share\n"
        );
        for (int commonLimit : COMMON_LIMITS) {
            long over = exceeding(commonLimit);
            report.append(
                String.format(
                    Locale.ROOT,
                    markdown ? "| %d | %,d | %.2f%% |%n" : "%5d   %,13d   %6.2f%%%n",
                    commonLimit,
                    over,
                    lines() == 0 ? 0.0 : 100.0 * over / lines()
                )
            );
        }
    }

    /**
     * Appends the section on the line-length rule at the effective limit: which lines it applies to, their
     * percentiles, and the shortest limit that code breaks could reach.
     *
     * @param report the report being written
     * @param limit the effective line-length limit
     * @param lineLengthEnabled whether the line-length rule is enabled
     * @param markdown whether to write Markdown rather than plain text
     */
    private void appendRuleScope(StringBuilder report, int limit, boolean lineLengthEnabled, boolean markdown) {
        report.append(String.format(Locale.ROOT, "%n%sLine-length rule at %d columns%n%n", section(markdown), limit));
        if (!lineLengthEnabled) {
            report.append("The line-length rule is disabled.\n");
            return;
        }
        int[] subject = (
            files.stream().flatMap(file -> file.lines().stream())
            .filter(line -> line.subjectToLimit(limit))
            .mapToInt(FileStatistics.Line::length).sorted().toArray()
        );
        report.append(String.format(
            Locale.ROOT,
            "%,d lines subject to the limit, %,d exempt, %,d over the limit.%n%n",
            subject.length,
            lines() - subject.length,
            subject.length - upperBound(subject, limit)
        ));
        appendPercentiles(report, subject, markdown);
        Feasible feasible = shortestFeasibleLimit();
        report.append("Shortest feasible limit (estimated from code breaks): ").append(feasible.limit());
        if (feasible.file() != null) {
            String quote = markdown ? "`" : "";

            report.append(", set by ").append(quote).append(feasible.file()).append(':')
            .append(feasible.line()).append(quote);
        }
        report.append(". Comments whose indivisible content exceeds the limit are exempt.\n");
    }

    /**
     * Appends the automatic limit and how it is chosen.
     *
     * @param report the report being written
     */
    private void appendAutomaticLimit(StringBuilder report) {
        report.append(String.format(Locale.ROOT, "%nAutomatic limit: %d.%n%n", automaticLimit()));
        report.append(
            "Uses code widths and breakable-comment floors, excluding exemptions and statistical outliers. "
            + "Chooses the smallest common limit that fits 99.9% of those widths, or rounds up to the next 10 columns. "
            + "Falls back to 120 when there are no widths to use.\n"
        );
    }

    /**
     * Appends the 20 widest lines that exceed the limit without being reported, with the reason each is exempt.
     *
     * @param report the report being written
     * @param limit the effective line-length limit
     * @param lineLengthEnabled whether the line-length rule is enabled
     * @param markdown whether to write Markdown rather than plain text
     */
    private void appendExemptLines(StringBuilder report, int limit, boolean lineLengthEnabled, boolean markdown) {
        List<NotableLine> notable = exemptLines(limit, lineLengthEnabled);
        if (notable.isEmpty()) {
            return;
        }
        report.append(
            markdown ? "\n| Exempt line above limit | Physical width | Reason |\n|---|--:|---|\n"
            : "\nExempt lines above the limit\n"
        );
        for (NotableLine entry : notable.subList(0, Math.min(20, notable.size()))) {
            report.append(String.format(
                Locale.ROOT,
                markdown ? "| `%s:%d` | %d | %s |%n" : "  %s:%d  %d columns (%s)%n",
                entry.file(),
                entry.line().number(),
                entry.line().length(),
                entry.reason()
            ));
        }
    }

    /**
     * Finds the lines that exceed the limit without being reported, widest first.
     *
     * @param limit the effective line-length limit
     * @param lineLengthEnabled whether the line-length rule is enabled
     *
     * @return each such line with the reason it is exempt, ordered by width, then file, then line number
     */
    private List<NotableLine> exemptLines(int limit, boolean lineLengthEnabled) {
        List<NotableLine> notable = new ArrayList<>();
        for (FileStatistics file : files) {
            for (FileStatistics.Line line : file.lines()) {
                if (line.length() > limit && (!lineLengthEnabled || !line.exceeds(limit))) {
                    String reason = !lineLengthEnabled ? "line-length rule disabled" : line.exemption();
                    notable.add(
                        new NotableLine(
                            file.name(),
                            line,
                            reason == null ? "comment's indivisible content exceeds the limit" : reason
                        )
                    );
                }
            }
        }
        notable.sort(
            Comparator.comparingInt((NotableLine line) -> line.line().length()).reversed()
            .thenComparing(NotableLine::file).thenComparingInt(line -> line.line().number())
        );
        return notable;
    }

    /**
     * Appends the count of physical outliers and the first 20 of them.
     *
     * @param report the report being written
     * @param markdown whether to write Markdown rather than plain text
     */
    private void appendOutliers(StringBuilder report, boolean markdown) {
        report.append(String.format(Locale.ROOT, "%nPhysical outliers: %,d.%n", outliers.size()));
        if (outliers.isEmpty()) {
            return;
        }
        if (markdown) {
            report.append("\n| File | Line | Length |\n|---|--:|--:|\n");
        }
        for (Outlier outlier : outliers.subList(0, Math.min(20, outliers.size()))) {
            report.append(
                String.format(
                    Locale.ROOT,
                    markdown ? "| `%s` | %d | %d |%n" : "  %s:%d  %d columns%n",
                    outlier.file(),
                    outlier.line(),
                    outlier.length()
                )
            );
        }
    }

    /**
     * The prefix of a section heading.
     *
     * @param markdown whether to write Markdown rather than plain text
     *
     * @return a second-level Markdown heading marker, or nothing in plain text
     */
    private static String section(boolean markdown) {
        return markdown ? "## " : "";
    }

    private static void appendPercentiles(StringBuilder report, int[] widths, boolean markdown) {
        report.append(
            markdown ? "| Median | 90% | 99% | 99.9% | Longest |\n|--:|--:|--:|--:|--:|\n"
            : "Median     90%     99%   99.9%   Longest\n"
        );
        report.append(String.format(
            Locale.ROOT,
            markdown ? "| %d | %d | %d | %d | %d |%n%n" : "%6d  %6d  %6d  %6d  %8d%n%n",
            percentile(widths, 0.5),
            percentile(widths, 0.9),
            percentile(widths, 0.99),
            percentile(widths, 0.999),
            percentile(widths, 1)
        ));
    }

    private record NotableLine(String file, FileStatistics.Line line, String reason) {
    }

    /**
     * The lines that are far out for their file or for the whole code base, as the outlier measure defines them: longer
     * than 80 columns and beyond the far-out fence of either.
     *
     * @return the outliers, longest first
     */
    private List<Outlier> findOutliers() {
        int codeFence = fence(lengths);
        List<Outlier> found = new ArrayList<>();
        for (FileStatistics file : files) {
            int[] sorted = file.sortedLengths();
            int fileFence = sorted.length < FENCE_MINIMUM_LINES ? Integer.MAX_VALUE : fence(sorted);
            for (FileStatistics.Line line : file.lines()) {
                if (
                    line.length() > OUTLIER_MINIMUM_LENGTH && (line.length() > fileFence || line.length() > codeFence)
                ) {
                    found.add(new Outlier(file.name(), line.number(), line.length()));
                }
            }
        }
        found.sort(
            Comparator.comparingInt(Outlier::length).reversed().thenComparing(Outlier::file).thenComparingInt(
                Outlier::line
            )
        );
        return List.copyOf(found);
    }

    /**
     * The measures of the lines that are not outliers, sorted, from which the automatic limit is chosen so that a few
     * generated or pathological lines cannot raise it.
     *
     * @return the measures
     */
    private int[] withoutOutliers() {
        int[] measures = files.stream().flatMap(file -> file.lines().stream()).filter(
            line -> line.exemption() == null
        ).mapToInt(
            FileStatistics.Line::measure
        ).sorted().toArray();
        int codeFence = fence(measures);
        List<Integer> kept = new ArrayList<>();
        for (FileStatistics file : files) {
            int[] sorted = file.lines().stream().filter(line -> line.exemption() == null).mapToInt(
                FileStatistics.Line::measure
            ).sorted().toArray();
            int fileFence = sorted.length < FENCE_MINIMUM_LINES ? Integer.MAX_VALUE : fence(sorted);
            for (FileStatistics.Line line : file.lines()) {
                int measure = line.measure();
                if (
                    line.exemption() == null && (
                        measure <= OUTLIER_MINIMUM_LENGTH || measure <= fileFence && measure <= codeFence
                    )
                ) {
                    kept.add(measure);
                }
            }
        }
        return kept.stream().mapToInt(Integer::intValue).sorted().toArray();
    }

    /**
     * The far-out fence of sorted lengths: the third quartile plus three times the interquartile range.
     *
     * @param sorted line lengths, in ascending order
     *
     * @return the fence; a length beyond it is far out
     */
    static int fence(int[] sorted) {
        if (sorted.length == 0) {
            return Integer.MAX_VALUE;
        }
        int first = percentile(sorted, 0.25);
        int third = percentile(sorted, 0.75);
        return third + 3 * (third - first);
    }

    /**
     * A percentile by nearest rank, as the report shows it.
     *
     * @param sorted values, in ascending order
     * @param fraction the share, from 0 to 1
     *
     * @return the value at that share, or 0 when there are none
     */
    static int percentile(int[] sorted, double fraction) {
        if (sorted.length == 0) {
            return 0;
        }
        int rank = (int) Math.ceil(fraction * sorted.length);
        return sorted[Math.max(0, Math.min(sorted.length - 1, rank - 1))];
    }

    /**
     * The index of the first value greater than the given one.
     *
     * @param sorted values, in ascending order
     * @param value the value
     *
     * @return the index, or the array's length when no value is greater
     */
    private static int upperBound(int[] sorted, int value) {
        int low = 0;
        int high = sorted.length;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (sorted[middle] <= value) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }
}
