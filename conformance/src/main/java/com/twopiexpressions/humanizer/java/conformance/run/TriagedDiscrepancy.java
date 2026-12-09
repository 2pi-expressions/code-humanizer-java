// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import com.twopiexpressions.humanizer.java.conformance.triage.TriageEntry;
import java.util.Optional;

/**
 * A discrepancy and the ledger entry that triages it, if any.
 *
 * @param discrepancy the discrepancy
 * @param triage the matching ledger entry
 */
public record TriagedDiscrepancy(Discrepancy discrepancy, Optional<TriageEntry> triage) {
}
