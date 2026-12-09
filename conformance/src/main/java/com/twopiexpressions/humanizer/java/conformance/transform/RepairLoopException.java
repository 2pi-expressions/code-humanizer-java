// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

/**
 * Repeated passes of a transform that return to an earlier state or never settle. The harness reports it as its kind.
 */
public final class RepairLoopException extends RuntimeException {

    /**
     * The kind of a pass that returned to an earlier state.
     */
    public static final String CYCLE = "REPAIR_CYCLE";

    /**
     * The kind of passes that still changed the state after their maximum.
     */
    public static final String DIVERGES = "REPAIR_DIVERGES";

    /**
     * Serialization version, which this exception never needs; Java asks for it.
     */
    private static final long serialVersionUID = 1L;

    private final String kind;

    /**
     * Creates the exception with its kind, {@link #CYCLE} or {@link #DIVERGES}, and a description.
     *
     * @param kind how the repair failed to settle: a cycle, or no end
     * @param message what happened
     */
    public RepairLoopException(String kind, String message) {
        super(message);
        this.kind = kind;
    }

    /**
     * The hard-failure kind: {@link #CYCLE} or {@link #DIVERGES}.
     */
    public String kind() {
        return kind;
    }
}
