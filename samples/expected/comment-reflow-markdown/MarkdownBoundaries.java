package samples.comments;

/// A line that ends with a backslash ends its paragraph with a
/// hard break \
/// so the words it no longer holds take a line of their own.
///
/// ***
///
/// A paragraph line whose next line is indented more deeply
/// than the margin
///         continues it, since indented code cannot interrupt a
///         paragraph here.
///
/// [reference]: https://example.com/a/reference/definition/that/is/kept/as/written
///
/// <p>An HTML block in Markdown documentation is kept exactly as it is written.</p>
///
/// An unclosed `code span keeps its line as written, however long that line is here.
///
/// > A block quote line that is far too long to fit within the limit of this sample.
///
/// 1. An ordered list item whose text is too long continues
///    under the item's text.
/// 2. A second item.
///
/// The next word would start a list if it began a line, so it
/// stays with this one -
/// and the rest of the sentence follows on the next line.
final class MarkdownBoundaries {
}
