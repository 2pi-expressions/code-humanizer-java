// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import java.util.ServiceLoader;

/**
 * The transforms available by identifier: the built-in ones, then those other projects declare in
 * {@code META-INF/services}.
 */
public final class Transformers {

    /**
     * Not instantiable: static members only.
     */
    private Transformers() {
        // Static methods only.
    }

    /**
     * A new instance of the transform with an identifier.
     *
     * @param id the rule's identifier
     */
    public static Transformer byId(String id) {
        return switch (id) {
            case "identity" -> new Identity();
            case "retab" -> new Retab();
            case "move-eol-comments" -> new MoveEolComments();
            case "block-eol-comments" -> new BlockEolComments();
            case "insert-braces" -> new InsertBraces();
            case "mutate" -> new Mutate();

            default -> ServiceLoader.load(Transformer.class)
                .stream()
                .map(ServiceLoader.Provider::get)
                .filter(transformer -> transformer.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown transform: " + id));
        };
    }
}
