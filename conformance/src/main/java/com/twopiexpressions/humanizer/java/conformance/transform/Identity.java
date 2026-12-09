// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;

/**
 * Changes nothing. Its runs exercise parsing, the lexer cross-check, and the checkers over the corpus.
 */
public final class Identity implements Transformer {

    @Override
    public String id() {
        return "identity";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return TransformResult.unchanged(unit.bytes());
    }
}
