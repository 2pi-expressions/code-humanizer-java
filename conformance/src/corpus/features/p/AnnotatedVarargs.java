package p;

/** Type annotations on varargs parameters. */
class AnnotatedVarargs {
    void spaced(Object @TypeUse ... values) {
    }

    void unspaced(String @TypeUse... names) {
    }

    void arrays(int[] @TypeUse ... rows) {
    }
}
