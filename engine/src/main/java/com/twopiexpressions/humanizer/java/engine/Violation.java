// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.syntax.Edit;
import java.util.List;
import java.util.Objects;

/**
 * A violation found by a rule, with the edits that repair it.
 *
 * @param finding what is reported
 * @param repair the edits that repair it; empty when it is not repairable
 */
public record Violation(Finding finding, List<Edit> repair) {

    /**
     * Checks the components and copies the edits.
     */
    public Violation {
        Objects.requireNonNull(finding, "finding");
        repair = List.copyOf(repair);
        if (finding.repairable() == repair.isEmpty()) {
            throw new IllegalArgumentException("A violation is repairable exactly when it has edits");
        }
    }

    /**
     * A violation that repair cannot fix.
     *
     * @param layout the layout it was found in
     * @param rule the rule's identifier
     * @param start the start of its range
     * @param end the end of its range
     * @param message the explanation
     *
     * @return the violation
     */
    public static Violation unrepairable(Layout layout, String rule, int start, int end, String message) {
        return new Violation(layout.finding(rule, start, end, message, false), List.of());
    }

    /**
     * A violation with its repair.
     *
     * @param layout the layout it was found in
     * @param rule the rule's identifier
     * @param start the start of its range
     * @param end the end of its range
     * @param message the explanation
     * @param repair the edits that repair it
     *
     * @return the violation
     */
    public static Violation repairable(
        Layout layout, String rule, int start, int end, String message, List<Edit> repair
    ) {
        return new Violation(layout.finding(rule, start, end, message, true), repair);
    }
}
