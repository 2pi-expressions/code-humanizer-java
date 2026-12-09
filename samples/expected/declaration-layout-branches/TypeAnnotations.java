import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class TypeAnnotations {
    @Target(ElementType.TYPE_USE)
    @interface Unit { String value(); }

    String
    @Unit(
        "metres"
    )
    [] distances;

    java.util.List<
        @Unit(
            "ratio"
        )
        String
    > ratios;
}
