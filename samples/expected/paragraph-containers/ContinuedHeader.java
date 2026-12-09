class ContinuedHeader {
    void plain() {
        for (var item :
                 java.util.List.of("one", "two"))
        if (item.length() > 1)
            System.out.println(item);
        for (int first = 0, second = 2; first < second; first++)
        if (first == 1)
            System.out.println(first);
    }

    @SuppressWarnings(
        value =
            "unused"
    )
    <T> void annotated(
        @SuppressWarnings(
            "unused"
        )
        final T value
    ) {}
}

class PseudoPositions {
    void forBodies(int[] values) {
        for
        (int value : values)
            continue;

        for
        (int value :
                values)
            continue;

        for (
                int value
                : values)
            continue;
        for (int value
                : values)
            continue;
    }

    int code(int argument) {
        return switch (argument) {
            case 1 ->
                   2;

            case 2, 3
                ->
                   4;

            default ->
                   0;
        };
    }
}
