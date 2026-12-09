package samples.keyvaluepairs;

/**
 * Any argument list or array initializer that ends in pairs
 * of distinct literal keys and their values.
 */
class Literals {

    // Pairs end a call; earlier elements go one per line.
    String formatted = format(
        template,
        locale,
        "name",  name,
        "count", count
    );

    Object[] row = {
        'a', alpha,
        'b', beta,
    };

    // Numeric keys align like numbers.
    Object codes = Map.of(
         1.5,  "a",
        10.25, "b",
         3,    "c"
    );

    Object table = codes(
        404, "Not Found",
        200, "OK",
        500, "Server Error"
    );

    // Plain: values like keys, repeated keys, and flags.
    Object words = List.of(
        "one",
        "two",
        "three",
        "four"
    );

    Object copy = copy(
        source,
        0,
        target,
        0,
        length
    );

    Object flags = make(
        null,
        true,
        alpha,
        false,
        beta
    );
}
