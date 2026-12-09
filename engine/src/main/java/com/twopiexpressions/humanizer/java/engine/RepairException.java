// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

/**
 * A repair that does not settle: its passes cycle, diverge, or produce a file the gap layer declines.
 */
public final class RepairException extends RuntimeException {

    /**
     * The kind of a repair whose passes return to an earlier text.
     */
    public static final String CYCLE = "cycle";

    /**
     * The kind of a repair whose passes still change the file after the maximum.
     */
    public static final String DIVERGES = "diverges";

    /**
     * The kind of a repair whose result the gap layer declines.
     */
    public static final String INVALID = "invalid";

    /**
     * Serialization version, which this exception never needs; Java asks for it.
     */
    private static final long serialVersionUID = 1L;

    private final String kind;

    /**
     * A failed repair.
     *
     * @param kind {@link #CYCLE}, {@link #DIVERGES}, or {@link #INVALID}
     * @param message what happened
     */
    public RepairException(String kind, String message) {
        super(message);
        this.kind = kind;
    }

    /**
     * The kind of failure.
     *
     * @return {@link #CYCLE}, {@link #DIVERGES}, or {@link #INVALID}
     */
    public String kind() {
        return kind;
    }
}
