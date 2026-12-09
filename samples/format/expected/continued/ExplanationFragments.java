class ExplanationFragments {
    static final String PAIRS = explanation(
        (
            "Put each element before the pairs on a line of its own, and each key and its value on a line of their" +
            " own, with spaces after the key's comma so that the values start in one column after the longest key;" +
            " when every value is a number, align the numbers on their decimal points, or on the right for integers." +
            " If such a line would not fit, put each key and each value on a line of its own, the value one unit" +
            " deeper than its key; with key-value-alignment preferred, first try the pairs without the extra spaces."
        )
    );

    static final String OPERATOR = explanation(
        (
            "Break the line before the operator, not after it, so that the next line begins with it. An assignment's" +
            " '=' may still end a line. With string reflow enabled, a '+' may join aligned quoted fragments at the" +
            " end of a line."
        )
    );

    private static String explanation(String text) {
        return text;
    }
}
