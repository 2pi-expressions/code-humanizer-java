enum SeparatorComments {
    BRIEF(1),
    DETAILED(2) {
        @Override
        int code() { return 2; }
    },
    SILENT(3),;

    private final int level;

    SeparatorComments(int level) {
        this.level = level;
    }

    int code() {
        return level;
    }

    static int sum(int left, int right) {
        return left + right;
    }

    static int total() {
        return sum(
            1 /* keep on this side */
            , 2
        );
    }
}
