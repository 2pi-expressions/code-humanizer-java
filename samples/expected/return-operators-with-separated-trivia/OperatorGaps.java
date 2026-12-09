class OperatorGaps {
    boolean strong(Object subject) {
        return (
            subject
            instanceof String name && !name.isEmpty()
        );
    }

    int op(int a, int b, boolean pick) {
        return (
            pick /* choose the initial value */
            ? a /* keep the practical default */
            : b
        );
    }

    int preserve(int first, int second) {
        return (
            first
          + // an attached comment
            second
        );
    }

    int escaped(int first, int second) {
        return first\u000a + second;
    }

    int cast(Object value) {
        return (
            (int) value
            + 1
        );
    }
}
