// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

/**
 * A failed self-check of the gap layer. The file is declined, never formatted.
 */
final class LayerDefect extends RuntimeException {

    /**
     * Serialization version, which this exception never needs; Java asks for it.
     */
    private static final long serialVersionUID = 1L;

    private final String check;
    private final int offset;

    /**
     * Creates a defect that a self-check found.
     *
     * @param check the self-check that failed
     * @param offset where in the file
     * @param message what was wrong
     */
    LayerDefect(String check, int offset, String message) {
        super(message);
        this.check = check;
        this.offset = offset;
    }

    /**
     * The name of the check that failed.
     */
    String check() {
        return check;
    }

    /**
     * The offset in the text where it failed.
     */
    int offset() {
        return offset;
    }
}
