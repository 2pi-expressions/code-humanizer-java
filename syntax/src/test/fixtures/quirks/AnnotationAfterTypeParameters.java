/** An annotation after a method's type parameters lies after the modifiers' span. */
class AnnotationAfterTypeParameters {
    public static <T> @Deprecated T first(T value) {
        return value;
    }
}
