class IsolatedTagLayouts {
    /**
     * Matches an input.
     * @param <T	> a value whose type controls the search mode
     */
    <T> void typeParameter(T value) { }

    /**
     * Matches a label.
     * @param label
     *     a depot label used to search the original
     *     catalogue
     */
    void plain(String label) { }

    /**
     * Remember the release.
     * @since 1.3
     */
    void release() { }

    /**
     * Refer to the catalogue.
     * @see java.util.Map.Entry
     */
    void reference() { }

    /**
     * Remain usable.
     * @param location
     *     CATALOGUE_KEY_QUICKLY_LOOKUP_STATION_NORTHEAST_SECTION
     */
    void indivisible(String location) { }

    /**
     * Retain all code in the preformatted example.
     * <pre>
     * @param location printed verbatim in a code example
     */
    void unclosedPreformatted(String location) { }

    /**
     * Retain the tag spelled inside the prose.
     * @param location writes several words before the literal @example
     */
    void apparentTag(String location) { }

    /**
     * Retain an irregular tag margin.
     * @param first the first parameter

     * @param next the next parameter
     */
    void missingMargin(String first, String next) { }

    /** @param data the item being processed */
    void tagOnOpeningLine(String data) { }
}
