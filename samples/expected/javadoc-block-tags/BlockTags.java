class BlockTags {
    /**
     * Renders a value for a literal {@code <pre>} marker.
     *
     * @param <T>
     *     the type of value passed by the caller
     *
     * @param value
     *     the value when supplied by the caller and the value to show in the
     *     result
     *
     * @return
     *     a rendered value with the exact spelling of {@code a  +  b} and
     *     {@link String#replace(char, char) a link}
     *
     * @throws IllegalArgumentException
     *     if the value cannot be represented without losing information about
     *     its original meaning
     */
    <T> String render(T value) {
        return value.toString();
    }
}
