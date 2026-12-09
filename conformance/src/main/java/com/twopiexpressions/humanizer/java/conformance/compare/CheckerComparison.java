// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.compare;

import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Compares checker findings: reference against new on one input, and reference on input against reference on output.
 */
public final class CheckerComparison {

    /**
     * A finding's rule and line, which two checkers' findings are matched on.
     *
     * @param rule the rule, in the new checker's names
     * @param line the line
     */
    private record Key(String rule, int line) {
    }

    /**
     * Not instantiable: static members only.
     */
    private CheckerComparison() {
        // Static methods only.
    }

    /**
     * Matches reference and new findings on the same input, for reference rules mapped to a new rule. Findings match by
     * new rule and line, in column order within a line.
     *
     * @param reference the reference checker's findings
     * @param fresh the new checker's findings
     * @param rules the map between the two checkers' rules
     * @param lines the lines
     */
    public static List<Discrepancy> agreement(
        List<Finding> reference, List<Finding> fresh, RuleMap rules, LineText lines
    ) {
        Map<Key, List<Finding>> referenceByKey = new HashMap<>();
        Map<Key, List<Finding>> freshByKey = new HashMap<>();

        for (Finding finding : reference) {
            Optional<String> target = rules.target(finding.rule());

            if (target.isPresent()) {
                referenceByKey.computeIfAbsent(new Key(target.get(), finding.line()), key -> new ArrayList<>()).add(
                    finding
                );
            }
        }
        Set<String> targets = rules.targets();

        for (Finding finding : fresh) {
            if (targets.contains(finding.rule())) {
                freshByKey.computeIfAbsent(new Key(finding.rule(), finding.line()), key -> new ArrayList<>()).add(
                    finding
                );
            }
        }
        Set<Key> keys = new TreeSet<>(Comparator.comparingInt(Key::line).thenComparing(Key::rule));
        keys.addAll(referenceByKey.keySet());
        keys.addAll(freshByKey.keySet());
        List<Discrepancy> discrepancies = new ArrayList<>();

        for (Key key : keys) {
            List<Finding> fromReference = byColumn(referenceByKey.getOrDefault(key, List.of()));
            List<Finding> fromNew = byColumn(freshByKey.getOrDefault(key, List.of()));
            String text = lines.line(key.line());
            int paired = Math.min(fromReference.size(), fromNew.size());

            for (int i = 0; i < paired; i++) {
                int referenceColumn = fromReference.get(i).column();
                int newColumn = fromNew.get(i).column();

                if (referenceColumn != newColumn) {
                    String detail = "reference column " + referenceColumn + ", new column " + newColumn;
                    discrepancies.add(
                        new Discrepancy(Discrepancy.Kind.COLUMN_DIFFERS, key.rule(), key.line(), text, detail)
                    );
                }
            }
            for (Finding finding : fromReference.subList(paired, fromReference.size())) {
                discrepancies.add(
                    new Discrepancy(
                        Discrepancy.Kind.REFERENCE_ONLY, finding.rule(), finding.line(), text, finding.message()
                    )
                );
            }
            for (Finding finding : fromNew.subList(paired, fromNew.size())) {
                discrepancies.add(
                    new Discrepancy(Discrepancy.Kind.NEW_ONLY, finding.rule(), finding.line(), text, finding.message())
                );
            }
        }
        return discrepancies;
    }

    /**
     * Output findings with no input finding of the same rule on a line with the same trimmed text.
     *
     * @param input the input
     * @param inputLines the input's lines
     * @param output the output
     * @param outputLines the output's lines
     */
    public static List<Discrepancy> newInOutput(
        List<Finding> input,
        LineText inputLines,
        List<Finding> output,
        LineText outputLines
    ) {
        Map<String, Integer> remaining = keyCounts(input, inputLines);
        List<Discrepancy> discrepancies = new ArrayList<>();

        for (Finding finding : output) {
            String text = outputLines.line(finding.line());

            if (!take(remaining, textKey(finding.rule(), text))) {
                Discrepancy.Kind kind = Discrepancy.Kind.REFERENCE_NEW_IN_OUTPUT;
                discrepancies.add(new Discrepancy(kind, finding.rule(), finding.line(), text, finding.message()));
            }
        }
        return discrepancies;
    }

    /**
     * The number of input findings with no output finding of the same rule and line text.
     *
     * @param input the input
     * @param inputLines the input's lines
     * @param output the output
     * @param outputLines the output's lines
     */
    public static int repaired(List<Finding> input, LineText inputLines, List<Finding> output, LineText outputLines) {
        Map<String, Integer> remaining = keyCounts(output, outputLines);
        int repaired = 0;

        for (Finding finding : input) {
            if (!take(remaining, textKey(finding.rule(), inputLines.line(finding.line())))) {
                repaired++;
            }
        }
        return repaired;
    }

    /**
     * How many findings each rule has on each line's text, so that findings on moved lines still match.
     *
     * @param findings the findings
     * @param lines the file's lines
     *
     * @return the counts, by rule and line text
     */
    private static Map<String, Integer> keyCounts(List<Finding> findings, LineText lines) {
        Map<String, Integer> counts = new HashMap<>();

        for (Finding finding : findings) {
            counts.merge(textKey(finding.rule(), lines.line(finding.line())), 1, Integer::sum);
        }
        return counts;
    }

    /**
     * Takes one finding of a key, if any is left.
     *
     * @param counts the counts left
     * @param key the key
     *
     * @return whether one was left
     */
    private static boolean take(Map<String, Integer> counts, String key) {
        int count = counts.getOrDefault(key, 0);

        if (count == 0) {
            return false;
        }
        counts.put(key, count - 1);
        return true;
    }

    /**
     * The key that matches findings by rule and by the text of their line.
     *
     * @param rule the rule
     * @param lineText the line's text
     *
     * @return the key
     */
    private static String textKey(String rule, String lineText) {
        return rule + "\n" + lineText;
    }

    /**
     * Findings in the order of their columns.
     *
     * @param findings the findings
     *
     * @return them, sorted
     */
    private static List<Finding> byColumn(List<Finding> findings) {
        return findings.stream().sorted(Comparator.comparingInt(Finding::column)).toList();
    }
}
