class WidthCommentAnchors {
    // A translated newline is not a
    // physical line break.
    int separate;\u000a        // A comment after a translated newline must stay behind it.

    int existing; /** The documentation of the next declaration must stay attached. */
    int documented;

    /* The argument starts on an unusual line,
       but the comment on the closing marker belongs to it. */ int inside = (
        1
    ); // use the default limit for this zone

    void run() {
        work(0); /* keep here */ work(1); // preserve both comment attachments
    }

    void work(int value) {}
}
