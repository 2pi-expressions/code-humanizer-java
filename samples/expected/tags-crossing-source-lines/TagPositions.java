/**
 * A box that keeps input data.
 * @param <T   > the owned item
 * @since
 */
class TagPositions<T> {
    /**
     * Returns the value for its caller.
     * @return
     *     whatthecallerprovidedbeforesetup
     */
    int number() {
        return 7;
    }

    /**
     * Calls a companion.
     * @see "The companion's manual"
     * @return the same value
     */
    int same() {
        return number();
    }

    /**
     * Calls a companion.
     * @see java.util.ArrayList#
     *     add(java.lang.Object) some text
     * @return the same value
     */
    int referenced() {
        return number();
    }

    /**
     * Returns a literal value.
     * @return
     *     the recorded value
     */
    int tabbed() {
        return 8;
    }
}
