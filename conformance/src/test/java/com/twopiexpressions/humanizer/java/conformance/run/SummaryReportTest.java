// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Renders run results with several groups, missing details, and reference results of each status, and checks the
 * grouping, ordering, counts, and the Markdown that keeps each value on its table row or list item.
 */
class SummaryReportTest {

    @Test
    void ordersUnsupportedReasonsAndUntriagedGroupsByTheirSizeAndFlattensLongDetails() {
        String longReason = "first line\r\nsecond `quoted` line " + "x".repeat(300);
        List<FileRecord> files = List.of(
            unsupported("A.java", ""),
            unsupported("B.java", longReason),
            unsupported("C.java", longReason),
            discrepant("D.java", new Discrepancy(Discrepancy.Kind.NEW_ONLY, "rule-a", 4, null, "only new")),
            discrepant("E.java", new Discrepancy(Discrepancy.Kind.REFERENCE_ONLY, "rule-b", 5, "int x;", null)),
            discrepant("F.java", new Discrepancy(Discrepancy.Kind.REFERENCE_ONLY, "rule-b", 6, "int y;", "again"))
        );

        String report = SummaryReport.render(new RunResult("test", "t", List.of(), files, List.of()));

        String flattened = ("first line second 'quoted' line " + "x".repeat(300)).substring(0, 297) + "...";
        assertThat(report).contains(
            "## Unsupported files\n\n### " + flattened + " (2)\n\n- e `B.java`\n- e `C.java`\n\n"
            + "### no reason given (1)\n\n- e `A.java`\n\n",

            "## Untriaged discrepancies\n\n### REFERENCE_ONLY rule-b (2)\n\n- e `E.java`:5 `int x;` \n"
            + "- e `F.java`:6 `int y;` again\n\n### NEW_ONLY rule-a (1)\n\n- e `D.java`:4 `` only new\n\n"
        );
    }

    @Test
    void countsUnparsedInputsAndBuildsTheReferenceBaselineFromCheckedFilesOnly() {
        List<Finding> findings = List.of(
            new Finding("rule-a", 1, 1, "first", false),
            new Finding("rule-a", 2, 1, "second", false),
            new Finding("rule-b", 3, 1, "third", false)
        );
        List<FileRecord> files = List.of(
            record("A.java", false, Map.of()),
            record("B.java", true, Map.of(Checkers.REFERENCE, CheckResult.unparsable("refused"))),
            record("C.java", true, Map.of(Checkers.REFERENCE, CheckResult.checked(findings)))
        );

        String report = SummaryReport.render(new RunResult("test", "t", List.of(), files, List.of()));

        assertThat(report).contains(
            "| e | 3 | 1 | 0 | 0 | 1 | 1 | 0 | 0 | 0 | 0 |",
            (
                "## Reference baseline\n" +
                "\n" +
                "| Rule | Findings | Files |\n" +
                "|---|--:|--:|\n" +
                "| rule-a | 2 | 1 |\n" +
                "| rule-b | 1 | 1 |\n"
            )
        );
    }

    private static FileRecord unsupported(String path, String reason) {
        return new FileRecord(
            "e", path, true, "UNSUPPORTED", reason, false, Optional.empty(), List.of(), List.of(), Map.of(), Map.of(), 0
        );
    }

    private static FileRecord discrepant(String path, Discrepancy discrepancy) {
        return new FileRecord(
            "e",
            path,
            true,
            "UNCHANGED",
            "",
            false,
            Optional.empty(),
            List.of(),
            List.of(new TriagedDiscrepancy(discrepancy, Optional.empty())),
            Map.of(),
            Map.of(),
            0
        );
    }

    private static FileRecord record(String path, boolean parsed, Map<String, CheckResult> checks) {
        return new FileRecord(
            "e", path, parsed, "UNCHANGED", "", false, Optional.empty(), List.of(), List.of(), checks, checks, 0
        );
    }
}
