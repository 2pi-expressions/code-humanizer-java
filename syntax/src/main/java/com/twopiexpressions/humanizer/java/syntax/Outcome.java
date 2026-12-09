// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.util.Objects;

/**
 * The result of reading a file: its model, or the reason it is declined.
 */
public sealed interface Outcome permits Outcome.Read, Outcome.Declined {

    /**
     * A file that was read.
     *
     * @param model the file's model
     */
    record Read(SourceModel model) implements Outcome {

        /**
         * Checks the model.
         */
        public Read {
            Objects.requireNonNull(model, "model");
        }
    }

    /**
     * A file that is declined, never formatted.
     *
     * @param reason why
     * @param diagnostic the position and message, when available
     */
    record Declined(String reason, Diagnostic diagnostic) implements Outcome {

        /**
         * A decline without a source position.
         *
         * @param reason why
         */
        public Declined(String reason) {
            this(reason, null);
        }

        /**
         * Checks the reason.
         */
        public Declined {
            Objects.requireNonNull(reason, "reason");
        }
    }

    /**
     * A positioned diagnostic on the physical source line, with a one-based UTF-16 column.
     *
     * @param line the one-based physical line number
     * @param column the one-based UTF-16 column on that line
     * @param sourceLine the line's text, without its terminator
     * @param message what is wrong there
     */
    record Diagnostic(int line, int column, String sourceLine, String message) {
    }
}
