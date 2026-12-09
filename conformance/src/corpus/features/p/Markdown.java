package p;

/// A class documented in Markdown.
///
/// It has **two** paragraphs.
class Markdown {

    /// Returns the answer.
    ///
    /// @return the answer
    int answer() {
        return 42;
    }

    /**
     * A traditional doc comment.
     *
     * @param value the value
     */
    void traditional(int value) {
    }

    @Deprecated
    /// After an annotation this is not the method's doc comment.
    void annotated() {
    }
}
