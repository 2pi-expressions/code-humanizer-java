import java.util.Map;

class ContextFields {
    static Object[] tags(
        Object prefix, int count, int total
    ) {
        return new Object[] {
            prefix,
            "a", /* current request
                   from the caller */
                count,
            "count of all items",
                total,
        };
    }

    Object pairs(
        int rank, int weight, String prefix
    ) {
        return record(
            prefix,
            1 + /* skip alignment through this comment */ 2,
            rank,
            (
                prefix.isEmpty()
                ? 19 : 20
            ),
            weight
        );
    }

    static Object numbers() {
        return Map.of(
            0X1p+2,        -1e-20,
              -0x1.234p+0,    125.0,
                15.125,     80000.500001
        );
    }

    static Object withLineBreaks(
        int light, int dark
    ) {
        return Map.of(
            "abc",          light,
            "longer label", dark
        );
    }

    private static Object record(Object... values) {
        return values;
    }
}
