// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import com.twopiexpressions.humanizer.java.conformance.triage.TriageEntry;
import java.util.List;

/**
 * The outcome of one run: one transform over the selected corpus entries.
 *
 * @param name the run name, such as {@code core-identity}
 * @param transformId the transform
 * @param checkerIds the checkers, in order
 * @param files a record per file, in corpus order
 * @param staleTriage ledger entries that matched nothing
 */
public record RunResult(
    String name,
    String transformId,
    List<String> checkerIds,
    List<FileRecord> files,
    List<TriageEntry> staleTriage
) {

    /**
     * The number of changed files.
     */
    public long changedCount() {
        return files.stream().filter(FileRecord::changed).count();
    }

    /**
     * The number of files the transform declined.
     */
    public long unsupportedCount() {
        return files.stream().filter(file -> file.transformStatus().equals("UNSUPPORTED")).count();
    }

    /**
     * The number of hard failures; the run fails when this is not zero.
     */
    public long hardFailureCount() {
        return files.stream().mapToLong(file -> file.failures().size()).sum();
    }

    /**
     * The number of discrepancies.
     */
    public long discrepancyCount() {
        return files.stream().mapToLong(file -> file.discrepancies().size()).sum();
    }

    /**
     * The number of discrepancies without a ledger entry.
     */
    public long untriagedCount() {
        return files.stream().mapToLong(FileRecord::untriagedCount).sum();
    }
}
