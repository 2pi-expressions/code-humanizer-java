// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.invariant.HardFailure;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything a run found for one file.
 *
 * @param entryId the corpus entry
 * @param path the file's display path
 * @param inputParsed whether javac parsed the input
 * @param transformStatus the transform status, or {@code CRASHED}
 * @param transformDetail the transform's reason for declining the file, or empty
 * @param changed whether the output differs from the input
 * @param expectedFailure the invariant a mutation had to break, for mutated files
 * @param failures the hard failures
 * @param discrepancies the discrepancies with their triage
 * @param inputChecks each checker's result on the input, by checker identifier
 * @param outputChecks each checker's result on the output, by checker identifier
 * @param repaired the number of findings present in the input and gone from the output
 */
public record FileRecord(
    String entryId,
    String path,
    boolean inputParsed,
    String transformStatus,
    String transformDetail,
    boolean changed,
    Optional<String> expectedFailure,
    List<HardFailure> failures,
    List<TriagedDiscrepancy> discrepancies,
    Map<String, CheckResult> inputChecks,
    Map<String, CheckResult> outputChecks,
    int repaired
) {

    /**
     * The number of discrepancies without a ledger entry.
     */
    public long untriagedCount() {
        return discrepancies.stream().filter(triaged -> triaged.triage().isEmpty()).count();
    }
}
