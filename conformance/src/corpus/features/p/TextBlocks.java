package p;

class TextBlocks {
    String plain = """
        Hello, "world".
          Indented line.
        """;

    String markers = """
        // not a comment
        /* not a comment either */
        """;

    String escapes = """
        Triple quote: \""" and a line \
        continuation, trailing space:\s
        tab:\t end""";

    String empty = """
        """;
}
