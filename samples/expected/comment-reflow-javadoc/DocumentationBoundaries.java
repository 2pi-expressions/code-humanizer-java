package samples.comments;

/**
 * An explicit break ends this paragraph even though its line
 * ends mid phrase<br>
 * so the words that no longer fit take a line of their own.
 *
 * <dl>
 *   <dt>A term</dt>
 *   <dd>A definition whose text is long enough to wrap onto a
 *   line of its own.</dd>
 * </dl>
 *
 * <table>
 *   <tr><td>A table cell whose row is far too long to fit within the limit</td></tr>
 * </table>
 *
 * {@snippet :
 * String snippet = "a snippet that spans lines is kept exactly as it is written";
 * }
 *
 * When a < b holds, this unclosed angle keeps the line as written, however long.
 *
 * {@link java.util.List the list interface, whose link text spans
 * two lines and stays as written even though this second line is long}
 *
 * int commented = compute(first, second, third, fourth, fifth, sixth);
 * return commented;
 *
 * NOSONAR keeps this line as it is written because a tool reads the line.
 *
 * A block tag cannot begin a line, so the name moves
 * with @Override and.
 *
 * @apiNote An unknown block tag whose description is long stays as written by both rules.
 */
final class DocumentationBoundaries {

    /**
     * Text that follows the opening marker on a line of its own
     * is kept as written here as well.
     */
    int opened;

    /**
     * Text that precedes the closing marker on its line is kept
     * as it is written here.
     */
    int closed;

    /**
     * A documentation line without a star is kept, since
     * javadoc-shape repairs its margin.
     */
    int unstarred;

    int before; /* A block comment that starts after code on its line is kept as it is,
                   and so is its next line, which is too long for the limit of the sample. */
}
