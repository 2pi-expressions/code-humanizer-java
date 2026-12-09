class CrowdedLines<
    A extends Number, B extends CharSequence
> {
    String write(String first, String second) {
        return first + second;
    }

    void collect(String input) {
        String first = write(
            input + /* keep with the terms */
            "a long first part of one line that cannot be abbreviated", "end");
        String second = write(
            input + input + input + input +
            /* continue this operand, not the argument list */
            input, input);
        String third = (
            write(
                input + input + input + input
                + input,
            "a separate argument")
        );
        String fourth = (
            write(
                input
                + input /* an argument comment that stays
            with the adjacent concatenation */, input)
        );
        if (!input.isEmpty()) {
            // explain the write
            write(input, first);
            write(input, second);
        }
        String[] parts = { // the comment introduces the contents of this array
            first, second, third, fourth
        };
        write(
            parts[
                0
            ], /* a second argument owns this comment */
            parts[1]
        );
    }

    class Nested
    implements java.io.Serializable, Runnable {
        @Override public void run() {}
    }
}
