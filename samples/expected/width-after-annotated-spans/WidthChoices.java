class WidthChoices {
    boolean valid(
        String input, String alternate
    ) {
        return (
            !input.isEmpty()
            && input.equals(alternate)
            && !alternate.isEmpty()
        );
    }

    int largest(
        int first, int second, int third
    ) {
        return (
            Math.max(
                first + second + third,
                first + third + second
            )
            - Math.min(first, second)
        );
    }

    int calc(int start) {
        if (start > 2) {
            start += largest(
                start, start + 2, start + 3
            );
        }
        else if (start < 2) {
            start -= largest(
                start, start - 2, start - 3
            );
        }
        else {
            start += largest(
                start, start + 4, start + 7
            ); // prefer the weighted range
        }
        return start;
    }

    int comment(int value) {
        for (int i = 0; i < value; i++) {
            value += (
                2
            ); // The counters reflect user-visible archived work.
        }
        return value;
    }
}
