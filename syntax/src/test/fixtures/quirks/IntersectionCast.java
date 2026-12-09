/** An intersection cast: the intersection type's span starts at the cast's '('. */
class IntersectionCast {
    Object m(Object value) {
        return (Runnable & java.io.Serializable) value;
    }
}
