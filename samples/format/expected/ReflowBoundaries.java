class ReflowBoundaries {
    String tab = f(
        "a b"	);

    String narrow = f(
                        "\n"
                        + "x"
    );

    String start = f(      (
        "a\n"
    )
    );

    String end = f(
                  (
                      "a\n"
                  )     );

    String f(String s) {
        return s;
    }
}
