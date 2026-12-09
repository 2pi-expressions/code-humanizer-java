class InlineReferences {
    /**
     * Converts a payload for downstream callers.
     *
     * @param <Value>
     *     the type passed through {@code List.of(new int[] {1, 2})} in the
     *     example
     *
     * @param payload
     *     the input followed by an indivisible
     *     {@link String#valueOf(Object) conversion example}
     *
     * @return
     *     the payload in its original type
     */
    <Value> Value identity(Value payload) {
        return payload;
    }

    /**
     * Leaves the author’s draft signature in place for correction.
     *
     * @param <Value > the draft name
     * @param payload the input to the draft example
     */
    <Value> void draft(Value payload) {
    }

    /**
     * Refers to a separately maintained guide.
     *
     * @see "A guide whose title is a quoted string"
     * @since 2.4 maintained with the guide
     */
    void quotedReference() {
    }

    /**
     * Retains an inline example that crosses a physical line.
     *
     * @param offset an example starts with {@code Math.max(0,
     *        offset)} and continues with this description
     * @since 2.4 maintained with the guide
     */
    void multilineInlineTag(int offset) {
    }
}
