class LiteralHead {
    String named(String key) {
        return (
            "[" + "archived folder"
            + normalizeAndValidate(key)
        );
    }

    String normalizeAndValidate(
        String literal
    ) {
        return literal;
    }

    int mask(int number) {
        return (
            21474836 + 31
            + (number & Integer.MAX_VALUE)
        );
    }

    String outer(String left, String right) {
        return (
            left + ':'
            + String.copyValueOf(
                right.toCharArray()
            ).concat(
                left
            )
        );
    }
}
