// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.triage;

import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * {@code conformance/triage.txt}. Matching marks entries as used, so one ledger instance serves one run.
 */
public final class TriageLedger {

    private final List<TriageEntry> entries;
    private final boolean[] used;

    /**
     * Creates a ledger.
     *
     * @param entries its entries
     */
    private TriageLedger(List<TriageEntry> entries) {
        this.entries = List.copyOf(entries);
        this.used = new boolean[entries.size()];
    }

    /**
     * A ledger without entries.
     */
    public static TriageLedger empty() {
        return new TriageLedger(List.of());
    }

    /**
     * Reads a ledger file; a missing file is an empty ledger.
     *
     * @param file the file
     *
     * @throws IOException when a file cannot be read or written
     */
    public static TriageLedger read(Path file) throws IOException {
        return Files.exists(file) ? parse(Files.readAllLines(file, StandardCharsets.UTF_8)) : empty();
    }

    /**
     * Parses ledger lines; blank lines and lines starting with {@code #} are skipped.
     *
     * @param lines the lines
     */
    public static TriageLedger parse(List<String> lines) {
        List<TriageEntry> entries = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);

            if (!line.isBlank() && !line.strip().startsWith("#")) {
                entries.add(TriageEntry.parse(line, i + 1));
            }
        }
        return new TriageLedger(entries);
    }

    /**
     * The first entry covering a discrepancy, which is then marked as used.
     *
     * @param entryId the corpus entry's identifier
     * @param path the path
     * @param discrepancy the discrepancy
     */
    public Optional<TriageEntry> match(String entryId, String path, Discrepancy discrepancy) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).matches(entryId, path, discrepancy)) {
                used[i] = true;
                return Optional.of(entries.get(i));
            }
        }
        return Optional.empty();
    }

    /**
     * Unused entries naming a corpus entry that the run covered. Entries for any corpus entry are never stale.
     *
     * @param coveredEntries the corpus entries the run covered
     */
    public List<TriageEntry> stale(Set<String> coveredEntries) {
        List<TriageEntry> stale = new ArrayList<>();

        for (int i = 0; i < entries.size(); i++) {
            if (!used[i] && coveredEntries.contains(entries.get(i).entry())) {
                stale.add(entries.get(i));
            }
        }
        return stale;
    }
}
