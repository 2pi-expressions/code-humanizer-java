class SignatureOffsets {
    /**
     * Holds a parameter.
     *
     * @param <T   > the documented type
     *
     * @param value a value that the caller wishes to be returned without any modification
     */
    <T> T keep(T value) { return value; }

    /**
     * Notes the published type.
     *
     * @since
     *
     * @see
     */
    void publish() {}

    /**
     * Notes the version.
     *
     * @since
     *     1.7 the first published release that accepts this input variant
     *
     * @param <U
     *     > the value type
     */
    <U> void version() {}

    /**
     * Sends an event at a named destination.
     *
     * @param value
     *     extraordinarily_long_unbreakable_identifier_for_an_external_destination
     */
    void send(String value) {}
}
