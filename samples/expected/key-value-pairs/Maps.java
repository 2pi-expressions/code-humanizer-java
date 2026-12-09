package samples.keyvaluepairs;

import static java.util.Map.entry;

import com.google.common.collect.ImmutableMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Map factories take alternating keys and values: pairs.
 */
class Maps {

    // Aligned pairs, one to a line, stay as they are.
    Map<String, Integer> aligned = Map.of(
        "one",       1,
        "eleven",   11,
        "hundred", 100
    );

    Map<String, String> words = Map.of(
        "one",     "I",
        "eleven",  "XI",
        "hundred", "C"
    );

    // Numbers align on decimal points, or on the right.
    Map<String, Number> numbers = Map.of(
        "half",   0.5,
        "ten",   10.25,
        "minus", -3,
        "long",   7L
    );

    // On one line, or with all pairs on one line, too.
    Map<String, Integer> oneLine = Map.of("a", 1, "b", 2);

    Map<String, Integer> single = Map.of("key", 1);

    Map<String, Integer> compact = Map.of(
        "one", 1, "eleven", 11
    );

    Map<String, Integer> unaligned = Map.of(
        "one",       1,
        "eleven",   11,
        "hundred", 100
    );

    Map<String, Integer> flat = Map.of(
        "one",     1,
        "eleven", 11
    );

    Map<String, Integer> wrapped = Map.of(
        "one",       1,
        "eleven",   11,
        "hundred", 100
    );

    Map<String, Integer> leadingCommas = Map.of(
        "one",     1,
        "eleven", 11
    );

    Map<String, Integer> commented = Map.of(
        // the small ones
        "one",     1, // first
        "eleven", 11 // last
    );

    Map<String, Integer> spanningOnePair = Map.of(
        "key", 1
    );

    Map<Integer, Integer> packed = Map.of(
        1, 2,
        3, 4,
        5, 6,
        7, 8
    );

    // Too long aligned: keys and values apart.
    Map<String, String> settings = Map.of(
        "source-level",
            "a release number, or 0 to infer it",
        "encoding",
            "a JVM charset name"
    );

    // A value that spans lines: keys and values apart.
    Map<String, Supplier<String>> lambdas = Map.of(
        "a",
            () -> {
                return "x";
            },
        "bb",
            () -> "y"
    );

    // Keys and values apart where aligned pairs fit.
    Map<String, Integer> split = Map.of(
        "one",     1,
        "eleven", 11
    );

    // Library factories and qualified names are pairs too.
    Object guava = ImmutableMap.<String, Integer>of(
        "one",     1,
        "eleven", 11
    );

    Object qualified = java.util.Map.of(
        "one",     1,
        "eleven", 11
    );

    // Map.ofEntries is a plain list of entries.
    Map<String, Integer> entries = Map.ofEntries(
        entry("one", 1),
        entry("eleven", 11)
    );
}
