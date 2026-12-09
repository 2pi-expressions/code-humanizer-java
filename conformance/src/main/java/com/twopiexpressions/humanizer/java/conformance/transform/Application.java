// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;

/**
 * One application of a transform: its result, or what it threw.
 *
 * @param result the result, or {@code null} if the transform threw
 * @param crash what the transform threw, or {@code null}
 */
public record Application(TransformResult result, Throwable crash) {

    /**
     * Applies a transform, catching what it throws.
     *
     * @param transformer the transform
     * @param unit the corpus file
     */
    public static Application of(Transformer transformer, SourceUnit unit) {
        try {
            TransformResult result = transformer.transform(unit);

            if (result == null) {
                return new Application(null, new NullPointerException("The transform returned null"));
            }
            return new Application(result, null);
        } catch (RuntimeException | StackOverflowError e) {
            return new Application(null, e);
        }
    }
}
