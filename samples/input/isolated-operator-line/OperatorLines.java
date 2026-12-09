class OperatorLines {
    int moving(int base, int adjustment) {
        return base /* The base stays. */ +
            adjustment;
    }

    int joining(int base, int adjustment) {
        return base
            +
            adjustment;
    }

    int separating(int base, int adjustment) {
        return base + /* The adjustment starts
                         on another line. */ adjustment;
    }

    int blocked(int base, int adjustment) {
        return base
            + /* The adjustment follows. */
            adjustment;
    }

    int choosing(int base, int adjustment) {
        return base < adjustment ?
            base :
            adjustment;
    }

    boolean plain(Object value) {
        return value instanceof
            String;
    }

    boolean binding(Object value) {
        return value instanceof final
            String name && !name.isEmpty();
    }
}
