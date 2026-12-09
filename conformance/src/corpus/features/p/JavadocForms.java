package p;

/** Javadoc tags, a snippet, an unclosed inline tag, text without leading asterisks, and degenerate comments. */
class JavadocForms {
    /**
     * {@inheritDoc}
     * {@literal <} {@code x < y} &lt; {@index term}
     *
     * @param <X> type
     * @see <a href="https://example.com">link</a>
     * @serialData data
     */
    <X> void tags() {
    }

    /**
     * {@snippet :
     *   int x = 1; // @highlight
     * }
     */
    void snippet() {
    }

    /**
     * {@code unclosed
     */
    void unclosed() {
    }

    /**
       Text without leading asterisks.
       @return value
     */
    int starless() {
        return 0;
    }

    /***/
    int empty;
    /**/
    int emptyBlock;
    /***** stars *****/
    int stars;

    /** See {@link #tags()}, {@linkplain java.util.List#of() of}, and {@value #CONSTANT}. */
    static final int CONSTANT = 1;
}
