import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class StructuredForms {
    @Target(ElementType.TYPE_USE)
    @interface Width { }

    record Compact(int width) {
        Compact { if (width < 0) throw new IllegalArgumentException(); }
    }

    record Explicit(int height) {
        Explicit(int height) { this.height = height; }
        Explicit() { this(0); }
    }

    enum State {
        @Deprecated PAUSED { @Override int code() { return -1; }}, RUNNING;
        int code() { return 1; }
    }

    <T extends Comparable<T>> int makeArray(int size, T value) {
        int[] inferred = new int @Width [size];
        int[][] sparse = new int @Width [size] @Width [];
        int @Width [] assigned;
        int @Width [] shared[];
        int @Width [] stacked[][];
        int minimum = - /* keep the unary minus */ 2_147_483_648;
        return inferred.length + sparse.length + minimum;
    }
}
