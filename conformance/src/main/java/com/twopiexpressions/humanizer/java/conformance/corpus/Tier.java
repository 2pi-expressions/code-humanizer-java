package com.twopiexpressions.humanizer.java.conformance.corpus;

import java.util.Locale;

/**
 * A corpus tier. Tiers are disjoint sets of entries.
 */
public enum Tier {
    /**
     * The core tier: small entries that every change runs over.
     */
    CORE,

    /**
     * Small permissively licensed projects and transformed copies for optional detection runs.
     */
    SMALL,

    /**
     * The extended tier: large entries, run before a slice is finished.
     */
    EXTENDED;

    /**
     * Parses the tier name used in the corpus manifest.
     *
     * @param text the text
     */
    public static Tier parse(String text) {
        return switch (text) {
            case "core" -> CORE;
            case "small" -> SMALL;
            case "extended" -> EXTENDED;
            default -> throw new IllegalArgumentException("Tier must be 'core', 'small', or 'extended': " + text);
        };
    }

    /**
     * The lower-case name used in the manifest and in run names.
     */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
