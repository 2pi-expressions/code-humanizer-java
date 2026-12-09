// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

/**
 * Fitted from the labeled Markdown corpus by ProseTraining.
 */
final class ProseModel {

    static final double THRESHOLD = 1.0;

    static final double[] COEFFICIENTS = {
        -1.670246, // BIAS
        0.011349, // WORDS
        0.642127, // FUNCTION_WORDS
        0.642888, // CONNECTORS
        2.712365, // SENTENCE_CASE
        1.253825, // SENTENCE_END
        0.024725, // PERIOD_SPACE
        -1.096098, // IDENTIFIERS
        -0.361990, // CALLS
        -0.782822, // OPERATORS
        -0.873582, // DELIMITERS
        -0.449573, // FLAGS
        -0.107185, // ESCAPES
        -0.490089, // SQL
        -0.225917, // SHELL
        -0.103602, // UTILITIES
        -0.289875, // URL
        -0.322202, // NUMERIC
    };

    private ProseModel() {
    }
}
