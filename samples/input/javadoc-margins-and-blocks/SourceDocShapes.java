class SourceDocShapes {
    /**
     * First paragraph, set out above a list.
     * <p>
     * Continue checking inputs one at a time.
     * </p>
     * <ol>
     * <li>A plain primary entry.</li>
     * <li>A footer following a description.</li>
     * </ol>
     */
    void phases() {}

    /* This ordinary comment stays here. */
    /**
     *
     * @param <T> a selected input value
     * @param value String with a retained inline {@code @state}
     * @return the same value for the caller
     */
    <T> T copy(T value) { return value; }

    /**
     * Contains preformatted data.
     * <pre>
     * initial epoch
     *
     * final epoch
     * </pre>
     *
     */
    int value() { return 2; }
}
