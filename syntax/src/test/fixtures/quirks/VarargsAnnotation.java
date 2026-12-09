/** A type annotation on varargs: javac puts it inside the element type's span. */
class VarargsAnnotation {
    void primitive(int @A ... values) {
    }

    void named(Object @A ... values) {
    }

    void parameterized(java.util.List<?> @A ... lists) {
    }

    void qualified(java.lang.Object @A ... values) {
    }
}
