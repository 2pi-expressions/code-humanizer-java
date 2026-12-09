package samples.comments;

final class PlainBoundaries {

    // Paragraphs of a run are rewrapped on their own, as the
    // blank comment line shows.
    //
    // ======================================================================
    // A run keeps its decoration lines, and this paragraph is
    // rewrapped between them.
    //
    // An example indented by four more spaces is kept as code:
    //
    //     String example = "an indented example that is longer than the limit allows";
    int first;

    /* First comment. */ /* A second block comment on the same line keeps both as written. */
    int second;

    /*
     * A paragraph in a block comment whose last line holds the
     * closing marker too.
     * Its closing line is kept as written, however long that line becomes here. */
    int third;

    //// Four slashes start a run of their own, which is
    //// rewrapped like any other run.
    // A run with two slashes follows it and stays apart.
    int fourth;
}
