class PairedClosers {
    int sum(int left, int right) {
        return left + right;
    }

    int escaped() {
        return sum(
            1, sum(
                2, 3)\u000a);
    }

    int repairable() {
        return sum(
            1, sum(
                2, 3)
        );
    }

    int withInnerSeparator() {
        return sum(
            1, sum(
                2, 3) /* Hold the value. */
        );
    }
}
