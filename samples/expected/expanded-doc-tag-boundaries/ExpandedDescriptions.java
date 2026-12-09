class ExpandedDescriptions {
    /**
     * Turns a name into a label.
     *
     * @param name
     *     the supplied name used when creating the new
     *     label
     *
     * @return
     *     the label
     */
    String label(String name) {
        return name;
    }

    /**
     * Turns a value into a label with a description.
     *
     * @param value
     *     The value appears on the label.
     *
     *     Preserve this paragraph with its description.
     * @return
     *     the label and description
     */
    String describe(String value) {
        return value;
    }

    /**
     * Describes a compact label.
     *
     * @param value
     *     the input value
     
     * @return
     *     the compact label
     */
    String compact(String value) {
        return value;
    }
}
