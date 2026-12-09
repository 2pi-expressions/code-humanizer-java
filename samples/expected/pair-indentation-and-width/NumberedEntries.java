import java.util.Map;

class NumberedEntries {
    Map<Integer, String> split(String label) {
        return Map.of(
            90311,
                label,
            -12,
                label + " in the north stairwell",
              7,
                label,
            40,
                label + " in the south stairwell"
        );
    }

    Map<Integer, String> align() {
        return Map.of(
            10001, "long",
              -11, "short",
                9, "tiny",
               50, "small"
        );
    }

    Map<Integer, String> aroundComment() {
        return Map.of(
              67, "later",
             /* optional */
               3, "now",
            9000, "earliest"
        );
    }

    double[] fractions = {
        1e5, 4.2,
        11e-5, -7.3,
        301e-10, +2.0
    };
}
