// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance;

import java.nio.file.Path;

/**
 * Locations that the Gradle test task passes to the tests.
 */
public final class TestPaths {

    private TestPaths() {
        // Static methods only.
    }

    /**
     * The repository root.
     */
    public static Path repoRoot() {
        String root = System.getProperty("humanizer.repoRoot");

        if (root == null) {
            throw new IllegalStateException("The system property humanizer.repoRoot is not set");
        }
        return Path.of(root);
    }
}
