// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import com.twopiexpressions.humanizer.java.conformance.invariant.HardFailure;
import com.twopiexpressions.humanizer.java.conformance.triage.TriageEntry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Renders {@code summary.md} for a run.
 */
public final class SummaryReport {

    /**
     * How many example files the report names for each kind of problem.
     */
    private static final int EXAMPLES = 3;

    /**
     * Not instantiable: static members only.
     */
    private SummaryReport() {
        // Static methods only.
    }

    /**
     * Writes the summary of a run.
     *
     * @param result the result
     * @param file the file
     *
     * @throws IOException when a file cannot be read or written
     */
    public static void write(RunResult result, Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, render(result));
    }

    /**
     * One line with the run's totals.
     *
     * @param result the result
     */
    public static String oneLine(RunResult result) {
        return String.format(
            Locale.ROOT,
            "%s: %d files, %d changed, %d unsupported, %d hard failures, %d discrepancies (%d untriaged).",
            result.name(),
            result.files().size(),
            result.changedCount(),
            result.unsupportedCount(),
            result.hardFailureCount(),
            result.discrepancyCount(),
            result.untriagedCount()
        );
    }

    /**
     * The summary as Markdown.
     *
     * @param result the result
     */
    public static String render(RunResult result) {
        StringBuilder md = new StringBuilder();
        md.append("# Conformance run ").append(result.name()).append("\n\n");
        md.append(oneLine(result)).append('\n');
        md.append("Transform `").append(result.transformId()).append("`; checkers: ");
        md.append(result.checkerIds().isEmpty() ? "none" : String.join(", ", result.checkerIds())).append(".\n");
        long mutated = result.files().stream().filter(file -> file.expectedFailure().isPresent()).count();

        if (mutated > 0) {
            md.append(mutated).append(" files mutated.\n");
        }
        md.append('\n');
        appendHardFailures(md, result);
        appendEntries(md, result);
        appendUnsupported(md, result);
        appendCounts(md, result);
        appendUntriaged(md, result);
        appendStale(md, result);
        appendBaseline(md, result);
        return md.toString();
    }

    /**
     * Lists the hard failures.
     *
     * @param md the report so far
     * @param result the run's result
     */
    private static void appendHardFailures(StringBuilder md, RunResult result) {
        md.append("## Hard failures\n\n");
        int count = 0;

        for (FileRecord file : result.files()) {
            for (HardFailure failure : file.failures()) {
                md.append("- ").append(file.entryId()).append(" `").append(file.path()).append("`: **");
                md.append(failure.kind()).append("** ").append(inline(failure.detail())).append('\n');
                count++;
            }
        }
        md.append(count == 0 ? "None.\n\n" : "\n");
    }

    /**
     * Tabulates each entry's counts.
     *
     * @param md the report so far
     * @param result the run's result
     */
    private static void appendEntries(StringBuilder md, RunResult result) {
        md.append("## Entries\n\n");
        md.append(
            "| Entry | Files | Not parsed by javac | Changed | Unsupported | Reference checked | Reference unparsable |"
        );
        md.append(" Reference failed | Hard failures | Discrepancies | Untriaged |\n");
        md.append("|---|--:|--:|--:|--:|--:|--:|--:|--:|--:|--:|\n");

        for (Map.Entry<String, List<FileRecord>> entry : byEntry(result).entrySet()) {
            List<FileRecord> files = entry.getValue();
            md.append("| ").append(entry.getKey());
            cell(md, files.size());
            cell(md, files.stream().filter(file -> !file.inputParsed()).count());
            cell(md, files.stream().filter(FileRecord::changed).count());
            cell(md, files.stream().filter(file -> file.transformStatus().equals("UNSUPPORTED")).count());
            cell(md, referenceCount(files, CheckResult.Status.CHECKED));
            cell(md, referenceCount(files, CheckResult.Status.UNPARSABLE));
            cell(md, referenceCount(files, CheckResult.Status.FAILED));
            cell(md, files.stream().mapToLong(file -> file.failures().size()).sum());
            cell(md, files.stream().mapToLong(file -> file.discrepancies().size()).sum());
            cell(md, files.stream().mapToLong(FileRecord::untriagedCount).sum());
            md.append(" |\n");
        }
        md.append('\n');
    }

    /**
     * Lists the files the transform does not support, with why.
     *
     * @param md the report so far
     * @param result the run's result
     */
    private static void appendUnsupported(StringBuilder md, RunResult result) {
        md.append("## Unsupported files\n\n");
        Map<String, List<String>> groups = new TreeMap<>();

        for (FileRecord file : result.files()) {
            if (file.transformStatus().equals("UNSUPPORTED")) {
                String reason = file.transformDetail().isEmpty() ? "no reason given" : inline(file.transformDetail());
                groups.computeIfAbsent(reason, key -> new ArrayList<>()).add(file.entryId() + " `" + file.path() + "`");
            }
        }
        if (groups.isEmpty()) {
            md.append("None.\n\n");
            return;
        }
        List<Map.Entry<String, List<String>>> ordered = new ArrayList<>(groups.entrySet());
        ordered.sort(Comparator.comparing((Map.Entry<String, List<String>> group) -> -group.getValue().size()));

        for (Map.Entry<String, List<String>> group : ordered) {
            List<String> files = group.getValue();
            md.append("### ").append(group.getKey()).append(" (").append(files.size()).append(")\n\n");

            for (String file : files.subList(0, Math.min(EXAMPLES, files.size()))) {
                md.append("- ").append(file).append('\n');
            }
            md.append('\n');
        }
    }

    /**
     * Counts the discrepancies by kind and rule.
     *
     * @param md the report so far
     * @param result the run's result
     */
    private static void appendCounts(StringBuilder md, RunResult result) {
        md.append("## Counts by kind\n\n");
        md.append("| Entry | Kind | Count | Untriaged |\n");
        md.append("|---|---|--:|--:|\n");
        int rows = 0;

        for (Map.Entry<String, List<FileRecord>> entry : byEntry(result).entrySet()) {
            Map<String, long[]> counts = new TreeMap<>();

            for (FileRecord file : entry.getValue()) {
                for (HardFailure failure : file.failures()) {
                    counts.computeIfAbsent("hard failure " + failure.kind(), key -> new long[2])[0]++;
                }
                for (TriagedDiscrepancy triaged : file.discrepancies()) {
                    long[] count = counts.computeIfAbsent(triaged.discrepancy().kind().name(), key -> new long[2]);
                    count[0]++;

                    if (triaged.triage().isEmpty()) {
                        count[1]++;
                    }
                }
            }
            for (Map.Entry<String, long[]> count : counts.entrySet()) {
                boolean failure = count.getKey().startsWith("hard failure");
                md.append("| ").append(entry.getKey()).append(" | ").append(count.getKey());
                cell(md, count.getValue()[0]);
                md.append(" | ").append(failure ? "n/a" : Long.toString(count.getValue()[1])).append(" |\n");
                rows++;
            }
        }
        md.append(rows == 0 ? "\nNone.\n\n" : "\n");
    }

    /**
     * Lists the discrepancies that the triage ledger does not explain.
     *
     * @param md the report so far
     * @param result the run's result
     */
    private static void appendUntriaged(StringBuilder md, RunResult result) {
        md.append("## Untriaged discrepancies\n\n");
        Map<String, List<String>> groups = new TreeMap<>();

        for (FileRecord file : result.files()) {
            for (TriagedDiscrepancy triaged : file.discrepancies()) {
                if (triaged.triage().isPresent()) {
                    continue;
                }
                Discrepancy discrepancy = triaged.discrepancy();
                String example = (
                    file.entryId() + " `" + file.path() + "`:" + discrepancy.line()
                    + " `" + inline(discrepancy.lineText()) + "` " + inline(discrepancy.detail())
                );
                groups.computeIfAbsent(discrepancy.kind() + " " + discrepancy.rule(), key -> new ArrayList<>()).add(
                    example
                );
            }
        }
        if (groups.isEmpty()) {
            md.append("None.\n\n");
            return;
        }
        List<Map.Entry<String, List<String>>> ordered = new ArrayList<>(groups.entrySet());
        ordered.sort(Comparator.comparing((Map.Entry<String, List<String>> group) -> -group.getValue().size()));

        for (Map.Entry<String, List<String>> group : ordered) {
            List<String> examples = group.getValue();
            md.append("### ").append(group.getKey()).append(" (").append(examples.size()).append(")\n\n");

            for (String example : examples.subList(0, Math.min(EXAMPLES, examples.size()))) {
                md.append("- ").append(example).append('\n');
            }
            md.append('\n');
        }
    }

    /**
     * Lists the ledger's entries that explained nothing in this run.
     *
     * @param md the report so far
     * @param result the run's result
     */
    private static void appendStale(StringBuilder md, RunResult result) {
        md.append("## Stale triage entries\n\n");

        if (result.staleTriage().isEmpty()) {
            md.append("None.\n\n");
            return;
        }
        for (TriageEntry entry : result.staleTriage()) {
            md.append("- ledger line ").append(entry.lineNumber()).append(": ").append(entry.entry()).append(" `");
            md.append(entry.file()).append("` ").append(entry.kind()).append(' ').append(entry.rule()).append(", ");
            md.append(entry.verdict()).append(": ").append(inline(entry.note())).append('\n');
        }
        md.append('\n');
    }

    /**
     * Counts the reference checker's findings by rule, as the baseline the other checker is compared with.
     *
     * @param md the report so far
     * @param result the run's result
     */
    private static void appendBaseline(StringBuilder md, RunResult result) {
        md.append("## Reference baseline\n\n");
        Map<String, long[]> rules = new TreeMap<>();

        for (FileRecord file : result.files()) {
            CheckResult reference = file.inputChecks().get(Checkers.REFERENCE);

            if (reference == null || !reference.isChecked()) {
                continue;
            }
            Set<String> seen = new HashSet<>();

            for (Finding finding : reference.findings()) {
                long[] count = rules.computeIfAbsent(finding.rule(), key -> new long[2]);
                count[0]++;

                if (seen.add(finding.rule())) {
                    count[1]++;
                }
            }
        }
        if (rules.isEmpty()) {
            md.append("No reference findings.\n");
            return;
        }
        md.append("| Rule | Findings | Files |\n|---|--:|--:|\n");
        List<Map.Entry<String, long[]>> ordered = new ArrayList<>(rules.entrySet());
        ordered.sort(Comparator.comparing((Map.Entry<String, long[]> rule) -> -rule.getValue()[0]));

        for (Map.Entry<String, long[]> rule : ordered) {
            md.append("| ").append(rule.getKey());
            cell(md, rule.getValue()[0]);
            cell(md, rule.getValue()[1]);
            md.append(" |\n");
        }
    }

    /**
     * The files' records, by entry.
     *
     * @param result the run's result
     *
     * @return the records
     */
    private static Map<String, List<FileRecord>> byEntry(RunResult result) {
        Map<String, List<FileRecord>> byEntry = new LinkedHashMap<>();

        for (FileRecord file : result.files()) {
            byEntry.computeIfAbsent(file.entryId(), key -> new ArrayList<>()).add(file);
        }
        return byEntry;
    }

    /**
     * How many files the reference checker gave a status.
     *
     * @param files the files' records
     * @param status the status
     *
     * @return the count
     */
    private static long referenceCount(List<FileRecord> files, CheckResult.Status status) {
        return (
            files.stream()
            .map(file -> file.inputChecks().get(Checkers.REFERENCE))
            .filter(check -> check != null && check.status() == status)
            .count()
        );
    }

    /**
     * Appends a table cell.
     *
     * @param md the report so far
     * @param value the cell's value
     */
    private static void cell(StringBuilder md, long value) {
        md.append(" | ").append(value);
    }

    /**
     * Text made safe for a Markdown table cell.
     *
     * @param text the text
     *
     * @return the safe text
     */
    private static String inline(String text) {
        if (text == null) {
            return "";
        }
        String flat = text.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').replace('`', '\'');
        return flat.length() <= 300 ? flat : flat.substring(0, 297) + "...";
    }
}
