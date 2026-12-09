// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;

/**
 * A transform found only through {@code META-INF/services}.
 */
public final class ServiceTestTransformer implements Transformer {

    @Override
    public String id() {
        return "service-test";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return TransformResult.unchanged(unit.bytes());
    }
}
