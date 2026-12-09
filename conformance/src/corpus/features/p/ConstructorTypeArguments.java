package p;

/** Explicit type arguments for a constructor. */
class ConstructorTypeArguments {
    <T> ConstructorTypeArguments(T value) {
    }

    static Object create() {
        return new <String>ConstructorTypeArguments("a");
    }
}
