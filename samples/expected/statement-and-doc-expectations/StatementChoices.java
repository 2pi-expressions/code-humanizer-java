class StatementChoices {
    boolean ready() { return false; }

    void mark() {}

    void test(boolean first, boolean second) {
        if (first) {
            mark();
        } else if (second) {
            mark();
        } else {
            mark();
        }

        do mark(); while (ready());

        int[] values = {
            1,
            2,
            3,
            Math.max(4, 5),
            6,
            7
        };
    }
}
