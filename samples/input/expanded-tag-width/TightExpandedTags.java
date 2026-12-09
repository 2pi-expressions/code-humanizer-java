class TightExpandedTags {
    /**
     * Returns the default.
     *
     * @return
     *     the_default_value_kept_in_the_registry                           
     */
    String label() { return "default"; }

    /**
     * Nullary marker.
     *
     * @param <T	> selects the compiled type
     * @return zero
     */
    <T> int value() { return 0; }

    /**
     * The published release.
     *
     * @since
     *     12 the documented schema was changed in release 12
     */
    void version() {}
}
