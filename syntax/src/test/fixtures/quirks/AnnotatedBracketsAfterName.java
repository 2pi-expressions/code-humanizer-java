import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class AnnotatedBracketsAfterName {
    @Target(ElementType.TYPE_USE)
    @interface Dimension {
    }

    String field @Dimension [];

    String method(String parameter @Dimension []) @Dimension [] {
        return parameter;
    }

    private String scalar, array @Dimension [];
}
