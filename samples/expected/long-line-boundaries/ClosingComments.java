class ClosingComments {
    String choose(Object primary, Object fallback) {
        return (
            (
                primary instanceof CharSequence sequence
                && sequence.length() > 0
            )
            ? sequence.toString()
            : String.valueOf(fallback)
        );
    }

    String describe() {
        return String.valueOf(
            java.util.List.of("primary", "fallback")
        ); // preserve argument order
    }

    String preview() {
        return String.valueOf(
            java.util.List.of("a" /* primary */, "b")
        ) /* computed */;
    }

    void adjust(String value) {
        if (value != null) {
            // normalize the input
            value = value.replace("before", "after");
        }
    }
}
