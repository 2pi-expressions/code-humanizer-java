class CaptureOrder {
    int a = 1, b = (
        3 + 5
    );
    int c = 7
        + 5, d = (
            8
        + 3
        );
    int[] inline = {
        1,
        2
    };

    int combine(int term) {
        int result = 3;
        result += (
            term
            + a
        );
        if (term == 1) return (3);
        int x = 5;
        for (int i = x + 1,
            next = i + 2; i < next; i++) {
            x = (
                i
                + (next + d)
            );
        }
        return (
            result > 1
            ? result
            : a + b
        );
    }

    int annotation() {
        Object object = new Object()
        {
            int content = 5 + 9;
        };
        return new int[]
        {
            4, 8
        }[0];
    }
}
