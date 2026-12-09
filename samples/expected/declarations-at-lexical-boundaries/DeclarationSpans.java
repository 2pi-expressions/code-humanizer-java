public \u000a @SpacedNames(
    {"one", "two"}
) \u000a final class DeclarationSpans {
    int amounts /* This annotation applies to the name. */ [] = {1, 2};

    int first = 1, second = 2; // The numbers are selected together.
    int third = 3;
        int fourth = 4;

    void result() {}

    void separator() {} /* A comment about the separator
        finishes before the other result method. */ void result(int size) {}
}

@interface SpacedNames {
    String[] value();
}
