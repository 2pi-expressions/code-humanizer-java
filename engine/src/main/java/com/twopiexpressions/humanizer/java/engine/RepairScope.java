// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import java.util.BitSet;
import java.util.Objects;

/**
 * A selection of one-based physical lines in the original input.
 *
 * @param lines the selected one-based line numbers; bit 0 is never set
 * @param spillover how a repair may use lines outside the selection
 */
public record RepairScope(BitSet lines, Spillover spillover) {

    /**
     * How a repair may use lines outside the selection.
     */
    public enum Spillover {
        /**
         * Preserve every outside line.
         */
        STRICT,

        /**
         * Prefer repairs within the selection, then admit the least expensive related repair.
         */
        MINIMAL,
    }

    /**
     * Copies the selection so a caller cannot change it during repair.
     */
    public RepairScope {
        lines = (BitSet) lines.clone();
        if (lines.get(0)) {
            throw new IllegalArgumentException("Line numbers begin at 1");
        }
        Objects.requireNonNull(spillover, "spillover");
    }

    @Override
    public BitSet lines() {
        return (BitSet) lines.clone();
    }
}
