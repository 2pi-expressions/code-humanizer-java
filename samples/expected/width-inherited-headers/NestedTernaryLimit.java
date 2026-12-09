class NestedTernaryLimit {
    String choose(
        boolean keep, int first, int second
    ) {
        return (
            2 + Math.min(first, second) > 3
            ? prefix(first, second) + " one"
            : prefix(second, first) + " two"
        );
    }

    String prefix(int first, int second) {
        return Integer.toString(
            first + second
        );
    }
}
