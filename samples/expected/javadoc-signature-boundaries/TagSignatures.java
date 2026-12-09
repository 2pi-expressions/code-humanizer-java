/**
 * Carries a value and provides a name for it.
 *
 * @param <T 	> the type that carries the value given to this method
 *     this description extends to a second line
 * @see <a href="#value()">the value accessor</a>
 * @since
 */
class TagSignatures<T> {
    /**
     * Returns the value.
     *
     * @return
     *     the value as stored in this holder
     *
     * @since 2.0
     *     the API has relied on it since this release
     */
    T value() {
        return null;
    }
}

/**
 * Describes an alternate holder.
 *
 * @param <T
 *     > the declared type is split across physical lines
 */
class SplitSignature<T> {}
