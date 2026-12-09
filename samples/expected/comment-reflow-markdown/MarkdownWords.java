package samples.comments;

/// The word after this one would begin a list at a line
/// start; - and the words after it.
///
/// A line that ends with two spaces ends its paragraph with a
/// hard break  
/// so the words it no longer holds take a line of their own
/// here.
///
/// ~~~
/// String tilde = "a tilde fence keeps its lines exactly as written in the example";
/// ~~~
///
/// {@code a code tag that spans
/// lines} is kept as written even though this first line of it is longer than the limit.
///
/// A link such as [the guide](https://example.com/guide) stays
/// whole in this long line here.
/// A full reference such as [the guide][guide] stays whole in
/// this long line here.
/// A bracket such as [x] that is no link is one word, however
/// long this line is.
/// A reference at the end of a long line such as this one stays
/// whole, as [the guide]
/// An unclosed [bracket keeps its line as written, however long that line becomes here.
/// An unclosed run of backticks at the end of a long line keeps the line as written ``
final class MarkdownWords {

    /// Returns the value for the key, with a description that
    /// continues on a second line.
    ///
    /// @param key the key whose value is looked up in the table
    ///   that this class maintains
    /// @param fallback the value for an absent key, with a
    ///   description that continues on a second line, two
    ///   columns deeper than its tag
    /// @return the value
    String value(String key, String fallback) {
        return key;
    }
}
