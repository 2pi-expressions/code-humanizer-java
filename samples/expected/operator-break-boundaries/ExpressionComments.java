class ExpressionComments {
    int compensate(int base, int adjustment) {
        return (
            base /* qualifies the adjustment */
            + adjustment
        );
    }

    int scale(int base, int factor) {
        return base /* factor on the next line
                         with its own note */ * factor;
    }

    int limit(int base, int adjustment) {
        return (
            base /* the base is always valid */
            + adjustment
        );
    }

    int locked(int base, int adjustment) {
        return (
            base
            + /* keep this note before the adjustment */
            adjustment
        );
    }

    boolean select(Object candidate) {
        return (
            candidate
            instanceof String selected && !selected.isEmpty()
        );
    }

    int compare(int a, int b) {
        return (
            a > b
            ? a
            : b
        );
    }

    int statements(int base) {
        int first = base
            + 1,
            second = (
                base
                - 1
            );
        first += (
            base
            * second
        );
        if (base > 0)
            return (
                first
                - second
            );
        return (
            second
            - first
        );
    }

    void withoutValue() {
        return;
    }
}
