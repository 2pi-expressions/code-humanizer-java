import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class AdjacentAnnotations {
    @Target({ ElementType.FIELD, ElementType.TYPE_USE })
    @interface Note { String value(); }

    @Deprecated \u000a @Note(
        "first marker already starts a Java line"
    ) \u000a int first;

    @Deprecated \u000a @Note(
        "only the last boundary can move"
    )
    int second;

    @Deprecated
    @Note(
        "only the first boundary can move"
    ) \u000a int third;

    public static final int shared = 9;
    final \u0073tatic public int preserved = 3;
}
