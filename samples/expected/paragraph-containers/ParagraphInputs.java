class ParagraphInputs {
    void take(int x, int y, int z) {
        int total = x + y + z;
    }

    void call(int first, int second) {
        take(
            first
            ,
            second
            + 7,

            3
        );
        take(
            (
            first
            ), (
            second
            + 7
            )
            ,
            3
        );
        /*
         * The next paragraph follows the content of a multiline comment. */

        int result = first
        + second;

        take(first,
            second,
            result);
    }
}
