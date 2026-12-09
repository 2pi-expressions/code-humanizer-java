import java.io.IOException;

final class TagMargins {
    /**
     * Describes a unit.
     *
     * @param <T
     *     > an intentionally split generic signature
     * @param unit text whose final word is a literal @next
     * @return the exact unit from the caller
     * @throws IOException when the input is impossible
     */
    <T> T read(T unit) throws IOException { return unit; }

    /**
     * An unstructured reference.
     * @see "an intentionally quoted note"
     * @since 2.1
     */
    final int version = 21;

    /**
     * Returns a value from the caller.
     * @param amount
     *     the measured value before the unit chooses its
     *     default
     *
     * @return
     *     the measured value
     */
    int measured(int amount) { return amount; }

    /// A value with recorded history.
    ///
    /// @param sample a word broad enough to span two lines
    /// @return the evaluated result
    int sample(int sample) { return sample; }
}
