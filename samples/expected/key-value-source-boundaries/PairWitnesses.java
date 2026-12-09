import java.util.Map;

class PairWitnesses {
    static Map<Integer, String> labels() {
        return Map.of(
             2, "two",
            12, "twelve"
        );
    }

    Object[] literalKeys() {
        return new Object[] {
            key(),
            "first",  key(),
            "second", key(),
        };
    }

    Object[] trailingComment() {
        return new Object[] {
            "first",  key(), /* The comment starts here
                              and finishes on the next line. */
            "second", key(),
        };
    }

    Map<String, String> withTextBlock() {
        return Map.of(
            "main",
                """
                Contents over two
                physical lines.
                """,
            "other",
                "Secondary text"
        );
    }

    Map<String, String> withLongKey() {
        return Map.of(
            key().concat(
                " suffix"
            ),
                "value",
            "other",
                "second value"
        );
    }

    String key() {
        return "type";
    }
}
