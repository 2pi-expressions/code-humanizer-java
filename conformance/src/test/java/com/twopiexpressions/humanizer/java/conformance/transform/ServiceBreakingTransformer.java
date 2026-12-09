// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import java.util.Arrays;

/**
 * A transform found only through {@code META-INF/services} that appends a stray closing brace, so that every output
 * fails to parse and a run over it reports hard failures.
 */
public final class ServiceBreakingTransformer implements Transformer {

    @Override
    public String id() {
        return "service-breaking";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        byte[] input = unit.bytes();
        byte[] output = Arrays.copyOf(input, input.length + 2);
        output[input.length] = '}';
        output[input.length + 1] = '\n';
        return TransformResult.changed(output);
    }
}
