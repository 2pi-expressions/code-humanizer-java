package com.twopiexpressions.humanizer.java.conformance.corpus;

import java.util.Objects;

/**
 * Layout configuration of a corpus entry, as defined in the formatting contract.
 *
 * @param indent the indentation unit
 * @param continuationLevels the indentation of continuation lines in units: 0 (paragraph style), 1, or 2
 */
public record Style(IndentUnit indent, int continuationLevels) {

    /**
     * The 2pi Code Humanizer default: four spaces and paragraph-style continuation.
     */
    public static final Style HUMANE = new Style(IndentUnit.ofSpaces(4), 0);

    /**
     * Validates the style.
     */
    public Style {
        Objects.requireNonNull(indent, "indent");

        if (continuationLevels < 0 || continuationLevels > 2) {
            throw new IllegalArgumentException(
                "Continuation indentation must be 0, 1, or 2 units: " + continuationLevels
            );
        }
    }
}
