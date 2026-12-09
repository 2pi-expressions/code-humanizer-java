class TightTagWidths {
    /**
     * Gets the item.
     *
     * @return                                the item
     */
    int item() { return 1; }

    /**
     * Calls a method.
     *
     * @see String#join(CharSequence,
     *     CharSequence...) the function used
     */
    void join() {}

    /**
     * Calls an overload.
     *
     * @see String#join(CharSequence,
          CharSequence...) the function used
     */
    void alternateJoin() {}

    /**
     * Keeps a value.
     *
     * @param <T    > the value type
     * @param value
     *     default_with_description                    
     */
    <T> T keep(T value) { return value; }
}
