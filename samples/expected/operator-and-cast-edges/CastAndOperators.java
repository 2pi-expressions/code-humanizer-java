import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.ArrayList;

class CastAndOperators {
    @Target(ElementType.TYPE_USE)
    @interface Units { }

    Object cast(Object measurement, int[] values, int index) {
        int size = values[index++] + +index;
        size = !false ? ( int )size : ~size;
        Object next = ( Runnable & java.io.Serializable )() -> { index(); };
        return ( @Units String @Units [] )measurement; // copy
    }

    private void index() { }

    @SafeVarargs final <T> void register(T @Units ... notes) {
        Object block = new ArrayList<T>() {{ clear(); }};
        try { index(); } catch (IllegalStateException | IllegalArgumentException ignored) { index(); }
    }
}
