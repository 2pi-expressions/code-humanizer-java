class InterruptedSeparators {
    void register(String... names) { }

    void names() {
        register(
            "one", /* comment on the first item
                           extends past the separator */ "two"
            // the comma cannot move across this comment
            , "three"
        );
    }
}
