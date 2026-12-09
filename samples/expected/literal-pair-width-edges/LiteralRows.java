import java.util.Map;

class LiteralRows {
    float[] numbers = {
        -0x1.2p5f, 7f, 6.0f,
        -(1.74f), 3f, 4f
    };

    Object[] formats(Object value) {
        return new Object[] {
            2,
            value,
            '\t', value,
            'x',  value,
            'y',  value,
        };
    }

    Object[] nonPairs(Object value) {
        return new Object[] {
            1, value,
            9, value,
            9, value
        };
    }

    Map<Integer, String> priorities(String text) {
        return Map.of(
            2, text /* ends the earlier value */
            , 400000, text
        );
    }

    Map<String, Integer> single() {
        return Map.of(
            "fallback", 7
        );
    }
}
