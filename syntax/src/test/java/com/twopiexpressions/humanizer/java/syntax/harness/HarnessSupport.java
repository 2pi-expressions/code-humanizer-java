// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.corpus.Style;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * Shared helpers of the harness components' tests.
 */
final class HarnessSupport {

    private HarnessSupport() {
        // Static methods only.
    }

    /**
     * A source unit at level 25 that is not on disk.
     *
     * @param fileName the unit's file name
     * @param text the source text
     *
     * @return the unit
     */
    static SourceUnit unit(String fileName, String text) {
        return unit(fileName, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * A source unit at level 25 that is not on disk.
     *
     * @param fileName the unit's file name
     * @param bytes the source bytes
     *
     * @return the unit
     */
    static SourceUnit unit(String fileName, byte[] bytes) {
        return new SourceUnit("t", "", Path.of("unused"), Path.of(fileName), bytes, 25, Style.HUMANE);
    }

    /**
     * The model of a text, which must be read.
     *
     * @param text the source text
     *
     * @return the model
     */
    static SourceModel model(String text) {
        return switch (GapRoundtrip.read(unit("T.java", text))) {
            case Outcome.Read read -> read.model();
            case Outcome.Declined declined -> throw new AssertionError(declined.reason());
        };
    }
}
