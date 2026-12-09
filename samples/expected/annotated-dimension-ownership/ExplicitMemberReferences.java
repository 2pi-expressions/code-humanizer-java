import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.UnaryOperator;

class ExplicitMemberReferences {
    static final class Holder {
        <T> Holder(T value) {}

        static <T> T same(T value) { return value; }
    }

    final Function<String, Holder> factory = Holder::<String>new;
    final UnaryOperator<String> explicit = Holder::<String>same;
    final UnaryOperator<String> inferred = Holder::same;
    final IntFunction<int[]> array = int[]::new;
}
