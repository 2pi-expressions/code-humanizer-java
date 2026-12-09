// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.check;

import java.util.ServiceLoader;

/**
 * The checkers available by identifier, those other projects declare in {@code META-INF/services}.
 */
public final class Checkers {

    /**
     * The identifier of a reference checker: when a run includes one, the other checker's findings on the input are
     * compared with its findings, and its findings on a changed output with those on the input.
     */
    public static final String REFERENCE = "reference";

    /**
     * Not instantiable: static members only.
     */
    private Checkers() {
        // Static methods only.
    }

    /**
     * A new instance of the checker with an identifier.
     *
     * @param id the rule's identifier
     */
    public static Checker byId(String id) {
        return (
            ServiceLoader.load(Checker.class)
            .stream()
            .map(ServiceLoader.Provider::get)
            .filter(checker -> checker.id().equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown checker: " + id))
        );
    }
}
