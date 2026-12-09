class RetainedForms {
    void read(
        String primary,
        String fallback,
        String exact
    ) {
        use(
            primary, /* a note on the first of these arguments
                       that must stay attached to the first */ fallback,
            exact + primary + fallback
        );
    }

    void use(
        String left,
        String center,
        String right
    ) { }

    java.util.function.Predicate<
        String
    > preview =
    value -> value.startsWith(
            "very-long-prefix-added-by-the-caller"
    );
}
