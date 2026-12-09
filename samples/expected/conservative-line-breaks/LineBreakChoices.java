class LineBreakChoices {
    @interface Label {
        String value();
    }

    @Label("indivisible annotation value that cannot fit within fifty-three columns")
    String report(String key, String value) {
        final String preserved = combine(key + "an indivisible Java literal whose spelling cannot be changed",
            value);
        final String breakable = combine(
            key + key + key + key + key, value
        );
        if (key.isEmpty()) {
            combine(
                value + value + value + value
                + value,
                key
            );
        }
        do combine(
            value + value + value + value + value,
            key
        ); while (
            key.isEmpty()
        );
        return markedCombine(key,
            /* a suffix marker that belongs to the value */ value);
    }

    String collection(String key, String value) {
        return combine(
            key + key + key + key + key + key, // the repeated key identifies this collection
            value);
    }

    String combine(String first, String second) {
        return first + second;
    }

    String markedCombine(
        String first, String second
    ) {
        return first + second;
    }
}
