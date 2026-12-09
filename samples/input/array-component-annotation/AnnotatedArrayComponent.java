import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class AnnotatedArrayComponent {
    java.lang.@Component String[] entries[] = {};

    @Target(ElementType.TYPE_USE)
    @interface Component {}
}
