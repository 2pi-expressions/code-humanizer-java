// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import java.util.Optional;

/**
 * A transform under test: a repair, or a harness calibration transform.
 */
public interface Transformer {

    /**
     * The transform's identifier, used in options and run names.
     */
    String id();

    /**
     * Transforms one file.
     *
     * @param unit the corpus file
     */
    TransformResult transform(SourceUnit unit);

    /**
     * The checker of the same implementation, whose repairable findings in this transform's output fail a run.
     */
    default Optional<String> pairedChecker() {
        return Optional.empty();
    }
}
