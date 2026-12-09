/* An initial note. *///header
class SpacingEdges {
    @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
    @interface Dim {}
    @interface Choice {}

    long val = \u0031\u006c;

    int[][] bounds = { {7},{ 9 } };

    int apply(final String @Dim... values) {
        return values [0].length();
    }

    Object cast(Object item) {
        return (Runnable&java.io.Serializable) item;
    }

    int choose(int key) {
        switch (key) {
            case 0:;; return 7;
            case 1: ; return 8;
            default:return 9;
        }
    }
    interface Marker {};
    @interface Note { ; }
    enum Stage { FIRST,; ; int value; ; }
    record Row(int number) { ; }
}
