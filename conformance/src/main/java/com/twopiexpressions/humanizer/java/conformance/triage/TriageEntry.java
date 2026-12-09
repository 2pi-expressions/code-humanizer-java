// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.triage;

import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * One line of the triage ledger.
 *
 * @param lineNumber
 *     the line of the ledger file
 *
 * @param entry
 *     the corpus entry, or {@code *}
 *
 * @param file
 *     the file's display path, or {@code *}
 *
 * @param kind
 *     the discrepancy kind, or {@code *}
 *
 * @param rule
 *     the rule, or {@code *}
 *
 * @param verdict
 *     the verdict
 *
 * @param note
 *     why
 *
 * @param line
 *     the trimmed line text, {@code *}, or {@code re:} and a regular expression; prefixed by {@code detail:} to match
 *     the discrepancy's detail instead
 */
public record TriageEntry(
    int lineNumber,
    String entry,
    String file,
    String kind,
    String rule,
    Verdict verdict,
    String note,
    String line
) {

    /**
     * Parses one ledger line.
     *
     * @param text the text
     * @param lineNumber the line's number in the ledger, for error messages
     */
    public static TriageEntry parse(String text, int lineNumber) {
        String[] fields = Arrays.stream(text.split(" \\| ", 7)).map(String::strip).toArray(String[]::new);

        if (fields.length != 7) {
            throw new IllegalArgumentException(
                "Triage ledger line " + lineNumber + ": expected 7 fields separated by ' | '"
            );
        }
        Verdict verdict;

        try {
            verdict = Verdict.valueOf(fields[4]);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                "Triage ledger line " + lineNumber + ": unknown verdict " + fields[4], e
            );
        }
        String pattern = fields[6].startsWith("detail:") ? fields[6].substring(7) : fields[6];

        if (pattern.startsWith("re:")) {
            Pattern.compile(pattern.substring(3));
        }
        return new TriageEntry(lineNumber, fields[0], fields[1], fields[2], fields[3], verdict, fields[5], fields[6]);
    }

    /**
     * Whether this entry covers a discrepancy found in a file of a corpus entry.
     *
     * @param entryId the corpus entry's identifier
     * @param path the path
     * @param discrepancy the discrepancy
     */
    public boolean matches(String entryId, String path, Discrepancy discrepancy) {
        return (
            any(entry, entryId)
            && any(file, path)
            && any(kind, discrepancy.kind().name())
            && any(rule, discrepancy.rule())
            && textMatches(discrepancy)
        );
    }

    /**
     * Whether a discrepancy's text matches the entry: exactly, by {@code *}, or by a regular expression after
     * {@code re:}; {@code detail:} matches the detail instead of the line.
     *
     * @param discrepancy the discrepancy
     *
     * @return whether it matches
     */
    private boolean textMatches(Discrepancy discrepancy) {
        boolean detail = line.startsWith("detail:");
        String pattern = detail ? line.substring(7) : line;
        String text = detail ? discrepancy.detail() : discrepancy.lineText();

        if (pattern.equals("*")) {
            return true;
        }
        if (pattern.startsWith("re:")) {
            return Pattern.compile(pattern.substring(3)).matcher(text).matches();
        }
        return pattern.equals(text);
    }

    /**
     * Whether a field matches a pattern: exactly, or by {@code *}.
     *
     * @param pattern the pattern
     * @param value the field
     *
     * @return whether it matches
     */
    private static boolean any(String pattern, String value) {
        return pattern.equals("*") || pattern.equals(value);
    }
}
