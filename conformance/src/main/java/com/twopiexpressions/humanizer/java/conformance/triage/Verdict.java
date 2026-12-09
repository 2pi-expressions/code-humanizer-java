// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.triage;

/**
 * How a discrepancy was triaged.
 */
public enum Verdict {
    /**
     * The reference checker is wrong.
     */
    REFERENCE_DEFECT,

    /**
     * The new implementation is wrong; stays listed until fixed.
     */
    NEW_DEFECT,

    /**
     * The implementations deliberately differ.
     */
    POLICY_DIFFERENCE,

    /**
     * Awaiting the maintainer's decision.
     */
    OPEN,
}
