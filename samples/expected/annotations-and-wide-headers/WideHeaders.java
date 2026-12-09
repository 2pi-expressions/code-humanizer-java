import java.io.IOException;
import java.io.UncheckedIOException;

class WideHeaders {
    @interface Note { String value(); }
    @interface Flags { boolean[] value(); }

    @Deprecated
    @Note(
        "A field with a long description and a deliberately nontrivial initializer"
    )
    @Flags({ true, false, true, true, false })
    final int total = Math.max(
        1, 2
    );

    @Deprecated
    @Flags({ true, false, true, true, false })
    @Note("Helper for the timeout condition")
    int widthBefore() {
        return total;
    }

    int worker(
        String sample,
        boolean active,
        int lower,
        int upper
    ) throws IOException, UncheckedIOException {
        int next = lower;
        while (active && next < upper) {
            next = calculate(
                Math.max(lower, upper), next, sample
            );
        }
        for (
            int position = lower; position
            < upper; position++
        ) {
            next = calculate(
                position, upper, sample
            );
        }
        return next;
    }

    int calculate(
        int current, int maximum, String value
    ) {
        return current + maximum + value.length();
    }

    static class Nested implements
        java.io.Serializable, java.lang.Runnable {
        @Override public void run() {}
    }
}
