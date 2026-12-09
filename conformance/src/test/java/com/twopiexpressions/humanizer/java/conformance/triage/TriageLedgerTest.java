// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.triage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TriageLedgerTest {

    private static final Discrepancy STAR = new Discrepancy(
        Discrepancy.Kind.REFERENCE_ONLY,
        "MissingWhitespaceViolation",
        3,
        "import java.util.*;",
        "detail"
    );

    private static final String EXACT = (
        "gson | a/B.java | REFERENCE_ONLY | MissingWhitespaceViolation | REFERENCE_DEFECT | star | import java.util.*;"
    );

    @Test
    void matchesExactEntries() {
        TriageLedger ledger = TriageLedger.parse(List.of("# header", EXACT));

        assertThat(ledger.match("gson", "a/B.java", STAR)).hasValueSatisfying(
            entry -> assertThat(entry.verdict()).isEqualTo(Verdict.REFERENCE_DEFECT)
        );
        assertThat(ledger.match("gson", "a/C.java", STAR)).isEmpty();
    }

    @Test
    void disregardsBlankRowsAndRejectsNearMatchesInOtherFields() {
        TriageLedger ledger = TriageLedger.parse(List.of("  ", EXACT));
        assertThat(ledger.match("guava", "a/B.java", STAR)).isEmpty();
        assertThat(ledger.match(
            "gson",
            "a/B.java",
            new Discrepancy(
                Discrepancy.Kind.NEW_ONLY, STAR.rule(), 3, STAR.lineText(), STAR.detail()
            )
        )).isEmpty();
        assertThat(ledger.match(
            "gson",
            "a/B.java",
            new Discrepancy(
                STAR.kind(), "another-rule", 3, STAR.lineText(), STAR.detail()
            )
        )).isEmpty();
        assertThat(ledger.match(
            "gson",
            "a/B.java",
            new Discrepancy(
                STAR.kind(), STAR.rule(), 3, "import java.util.List;", STAR.detail()
            )
        )).isEmpty();
        assertThat(ledger.match("gson", "a/B.java", STAR)).hasValueSatisfying(
            entry -> assertThat(entry.lineNumber()).isEqualTo(2)
        );
    }

    @Test
    void usesAnEmptyLedgerUntilTheOptionalFileExists(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("triage.txt");
        assertThat(TriageLedger.read(file).match("gson", "a/B.java", STAR)).isEmpty();

        Files.writeString(file, EXACT + "\n");
        assertThat(TriageLedger.read(file).match("gson", "a/B.java", STAR)).hasValueSatisfying(
            entry -> assertThat(entry.verdict()).isEqualTo(Verdict.REFERENCE_DEFECT)
        );
    }

    @Test
    void matchesWildcardsAndPatterns() {
        TriageLedger ledger = TriageLedger.parse(
            List.of("* | * | REFERENCE_ONLY | * | OPEN | any star import | re:^import .*\\*;$")
        );

        assertThat(ledger.match("any", "Any.java", STAR)).isPresent();
    }

    @Test
    void theFirstMatchingEntryWins() {
        TriageLedger ledger = TriageLedger.parse(List.of("* | * | * | * | OPEN | first | *", EXACT));

        assertThat(ledger.match("gson", "a/B.java", STAR)).hasValueSatisfying(
            entry -> assertThat(entry.note()).isEqualTo("first")
        );
    }

    @Test
    void reportsUnusedEntriesOfCoveredCorpusEntriesAsStale() {
        TriageLedger ledger = TriageLedger.parse(
            List.of(
                EXACT,
                "gson | gone.java | REFERENCE_ONLY | * | OPEN | stale | *",
                "guava | x.java | REFERENCE_ONLY | * | OPEN | not covered | *",
                "* | * | NEW_ONLY | * | OPEN | wildcard entry | *"
            )
        );
        ledger.match("gson", "a/B.java", STAR);

        assertThat(ledger.stale(Set.of("gson"))).extracting(TriageEntry::note).containsExactly("stale");
    }

    @Test
    void matchesDetailsWhenTheLineFieldSaysSo() {
        TriageLedger ledger = TriageLedger.parse(
            List.of(
                "* | * | REFERENCE_ONLY | * | OPEN | exact | detail:detail",
                "* | * | NEW_ONLY | * | OPEN | pattern | detail:re:^A multi-line do body.*"
            )
        );
        Discrepancy newOnly = new Discrepancy(
            Discrepancy.Kind.NEW_ONLY, "r", 2, "x++;", "A multi-line do body must be a block"
        );

        assertThat(ledger.match("e", "f", STAR)).hasValueSatisfying(
            entry -> assertThat(entry.note()).isEqualTo("exact")
        );
        assertThat(ledger.match("e", "f", newOnly)).hasValueSatisfying(
            entry -> assertThat(entry.note()).isEqualTo("pattern")
        );
    }

    @Test
    void rejectsMalformedLines() {
        assertThatThrownBy(() -> TriageLedger.parse(List.of("a | b | c")))
        .hasMessage("Triage ledger line 1: expected 7 fields separated by ' | '");

        assertThatThrownBy(() -> TriageLedger.parse(List.of("a | b | c | d | MAYBE | n | l")))
        .hasMessage("Triage ledger line 1: unknown verdict MAYBE");
    }
}
