package samples.comments;

/// Markdown documentation is rewrapped between words, as
/// traditional documentation is.
/// A long line that ends in the middle of a phrase continues on
/// the next line.
///
/// - A list item whose text is too long continues aligned under
///   the text of its item.
/// - A short item.
///
/// Code spans such as `map.getOrDefault(key, fallback)` and
/// links such as [the map interface][java.util.Map] stay whole.
///
/// # A heading that is far too long to fit within the limit of this sample
///
/// | Column | Meaning of the column in this table, which is too long |
/// |---|---|
///
///     int indented = "indented code is kept exactly as written in the example";
///
/// ```java
/// String fenced = "fenced code is kept exactly as written however long it is";
/// ```
final class MarkdownDocumentation {

    /// Returns the value for a key.
    ///
    /// @param key the key whose value is looked up in the table
    ///     that this class maintains
    /// @return the value that the table holds for the key, or
    ///     the fallback when it has none
    String value(String key) {
        return key;
    }

    /// Returns the fallback.
    ///
    /// @param key the key, which a description that continues
    ///     on a second line explains, and whose first line is
    ///     too long for the limit of this sample
    /// @return the fallback value of the table, or the empty
    ///     string when the table has no fallback
    String fallback(String key) {
        return "";
    }
}
