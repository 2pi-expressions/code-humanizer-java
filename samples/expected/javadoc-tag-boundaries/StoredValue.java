import java.io.ObjectStreamField;

/**
 * The serialized representation.
 *
 * @param <Value>
 *     the stored value that represents a configured mapping
 *
 * @since 2
 *     recorded by the lookup table
 *
 * @see java.util.Map#get(java.lang.Object)
 *     the related lookup operation
 */
class StoredValue<Value> {
    /**
     * The serialized fields.
     *
     * @serialField key java.lang.String
     *     the key for the stored value
     */
    private static final ObjectStreamField[] serialPersistentFields = {};

    /**
     * The tagged section includes a custom source annotation.
     *
     * @custom preserve this tag's layout
     * @since 3 beside the custom tag
     */
    void customTag() {
    }

    /**
     * Preserves preformatted text in a tag.
     *
     * @param expression the expression to reproduce with this example
     * <pre>
     *   lookup(expression)
     * </pre> in the original order
     */
    void withExample(String expression) {
    }
}
