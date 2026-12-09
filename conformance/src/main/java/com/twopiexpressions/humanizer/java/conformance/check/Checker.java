// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.check;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;

/**
 * A checker under comparison.
 */
public interface Checker {

    /**
     * The checker's identifier, used in reports.
     */
    String id();

    /**
     * Checks one file.
     *
     * @param unit the corpus file
     */
    CheckResult check(SourceUnit unit);
}
