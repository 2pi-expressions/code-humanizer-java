import java.util.Map;

class PairedTables {
    static final int FLAG = 7;

    Object[] summarize(Object answer) {
        return new Object[] {
            FLAG,
            answer,
            1,
                identify(
                    answer
                ),
            20, /* belongs to key */
                answer,
            300,
                answer /* keep with value */
        };
    }

    Map<String, Integer> priorities() {
        return Map.of(
            "key with a headline",
                1,
            "key",
                13 // keep with this value
        );
    }

    Object identify(Object value) { return value; }
}
