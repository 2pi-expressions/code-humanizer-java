import java.io.Serializable;
import java.util.function.IntUnaryOperator;

class ContextualOperators<T extends Runnable & Serializable> {
    int score(int[] values) {
        int total = 0;
        for (int value : values) {
            total += value;
        }
        assert total >= 0 : "expected a nonnegative score";

        IntUnaryOperator increment = value -> value + 1;
        try {
            return switch (total) {
                case 0 -> increment.applyAsInt(0);
                default -> increment.applyAsInt(total);
            };
        } catch (IllegalArgumentException | IllegalStateException failure) {
            return -1;
        }
    }

    Object task() {
        return (Runnable & Serializable) () -> { /* optional callback */ };
    }

    void count(int limit) {
        for (int i = 0; i < limit; i++) {
            score(new int[]{ i });
        }
    }
}
