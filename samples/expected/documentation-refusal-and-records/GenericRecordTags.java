import java.util.List;

/**
 * Stores a fallback value and its aliases.
 * @param <T> the value type
 * @param aliases aliases known to the lookup
 */
record GenericRecordTags<T>(T value, List<T> aliases) {
    /**
     * Returns a normalized value.
     * @param <U> auxiliary type for a diagnostic
     * @param note additional diagnostic data
     */
    <U> T locate(U note) { return value; }
}
