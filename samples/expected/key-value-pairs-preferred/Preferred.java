package samples.keyvaluepairs;

import java.util.Map;

/**
 * Aligned if that fits, else unaligned if that fits.
 */
class Preferred {

    Map<String, String> fits = Map.of(
        "a",            "value",
        "a-longer-key", "x"
    );

    Map<String, String> onlyUnaligned = Map.of(
        "a", "a value that is long, quite long",
        "a-much-longer-key", "x"
    );

    Map<String, String> neither = Map.of(
        "source-level",
            "a release number, or 0 to infer it",
        "encoding",
            "a JVM charset name"
    );
}
