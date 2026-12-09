// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.check;

import java.util.List;

/**
 * What a checker reported for one file.
 *
 * @param status whether the file was checked
 * @param findings the findings when checked; empty otherwise
 * @param problem why the file was not checked, or {@code null}
 */
public record CheckResult(Status status, List<Finding> findings, String problem) {

    /**
     * Whether the checker checked the file.
     */
    public enum Status {
        /**
         * The checker read and checked the file.
         */
        CHECKED,

        /**
         * The checker could not parse the file.
         */
        UNPARSABLE,

        /**
         * The checker failed while checking the file.
         */
        FAILED,
    }

    /**
     * Copies the findings.
     */
    public CheckResult {
        findings = List.copyOf(findings);
    }

    /**
     * A checked file.
     *
     * @param findings the findings
     */
    public static CheckResult checked(List<Finding> findings) {
        return new CheckResult(Status.CHECKED, findings, null);
    }

    /**
     * A file the checker could not parse.
     *
     * @param problem what went wrong
     */
    public static CheckResult unparsable(String problem) {
        return new CheckResult(Status.UNPARSABLE, List.of(), problem);
    }

    /**
     * A file the checker failed on.
     *
     * @param problem what went wrong
     */
    public static CheckResult failed(String problem) {
        return new CheckResult(Status.FAILED, List.of(), problem);
    }

    /**
     * Whether the status is {@link Status#CHECKED}.
     */
    public boolean isChecked() {
        return status == Status.CHECKED;
    }
}
