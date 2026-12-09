class NestedExpressions {
    int score(int first, int second, int last) {
        return (
            0 + find(first, second)
            + 1 + find(second, last)
            + 2 + find(first, last)
        );
    }

    int find(int first, int last) {
        return first + last;
    }

    int[][] matrix = {
        { 1, 2, 3 }, { 4, 5, 6 }, { 7, 8, 9 }
    };

    int index(
        int[] items,
        int currentPosition,
        int nextPosition
    ) {
        return items[
            Math.min(
                currentPosition * 31 + nextPosition,
            Math.max(
                currentPosition - nextPosition,
                items.length - 1
            )
        )];
    }

    void repeat(int total, int offset) {
        if (total > 0) {
            while (offset >= 0) {
                offset = (
                    find(offset, total)
                    - find(offset, total / 2)
                );
            }
        }
    }
}
