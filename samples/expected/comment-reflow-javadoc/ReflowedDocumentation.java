package samples.comments;

/**
 * Comment reflow rewraps documentation prose that is too long
 * for its line, between words.
 * The words that no longer fit continue on the next line,
 * because the long line ends in the middle of a phrase. Short
 * lines are not joined.
 *
 * <p>A paragraph that begins with a tag keeps the tag at its
 * start and wraps its text.
 * A long line that ends a sentence keeps the break that follows
 * it, as here.
 * This line stays as written.
 *
 * <ul>
 *   <li>A list item whose text is long enough to need a second
 *   line of its own.</li>
 *   <li>A short item.</li>
 * </ul>
 *
 * <p>Inline tags such as
 * {@link java.util.Map#getOrDefault(Object, Object) the getter}
 * stay whole.
 * So do <a href="https://example.com/a/long/address">links</a>
 * and the name of @Override here.
 *
 * <h2>A heading that is far too long to fit within the limit of this sample</h2>
 *
 * <pre>
 * String code = "kept exactly as written, however long the line becomes in the example";
 * </pre>
 *
 * {@code
 *     int kept = "a code tag that spans lines and holds a line longer than the limit".length();
 * }
 */
final class ReflowedDocumentation {

    /**
     * A count whose documentation needs a space after its star
     * and is too long for the line.
     */
    int count;

    /**
     * Returns the value for a key, rewrapped because its first
     * line is too long to fit.
     *
     * @param key
     *     the key whose value is looked up in the table of
     *     values that this class keeps
     *
     * @return
     *     the value
     */
    String value(String key) {
        return key;
    }
}
