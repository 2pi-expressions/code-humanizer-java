// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformer;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.ReadOptions;
import com.twopiexpressions.humanizer.java.syntax.Syntax;

/**
 * Reads a file into the gap layer's model and claims the text rebuilt from its tokens unchanged, so that any
 * difference fails invariant I1. A file the layer declines is unsupported, with the reason.
 */
public final class GapRoundtrip implements Transformer {

    @Override
    public String id() {
        return "gap-roundtrip";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return switch (read(unit)) {
            case Outcome.Read read -> TransformResult.unchanged(read.model().bytes());
            case Outcome.Declined declined -> TransformResult.unsupported(unit.bytes(), declined.reason());
        };
    }

    /**
     * Reads a corpus file at its entry's source level.
     *
     * @param unit the corpus file
     */
    static Outcome read(SourceUnit unit) {
        return Syntax.read(unit.bytes(), ReadOptions.of(unit.fileName()).withSourceLevel(unit.sourceLevel()));
    }
}
