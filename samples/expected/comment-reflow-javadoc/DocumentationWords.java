package samples.comments;

/**
 * Aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa @Override
 *
 * Block tag names that cannot begin a line move
 * together @first @second and the words after them.
 *
 * {@link java.util.Map#getOrDefault(Object, Object) the getter that returns the default}
 * A long prose line that follows the long link in the same
 * paragraph is still rewrapped.
 *
 * </p>Text after a closing paragraph tag is kept as written, however long its line is.
 *
 * Nested braces such as {@code new int[] {1, 2}}, a set {1, 2}
 * and a stray } stay in this long paragraph.
 *
 * {@literal a literal tag that spans
 * lines} is kept as written even though this first line of it is longer than the limit.
 */
final class DocumentationWords {
}
