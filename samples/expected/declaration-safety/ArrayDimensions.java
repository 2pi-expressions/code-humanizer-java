import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/**
 * Dimensions have their own comments and annotations.
 */
class ArrayDimensions {
    int withComment /* dimension */ [];
    String annotated @Mark [];
    String @Mark [] annotatedType[];
    String annotatedDeclarator[] @Mark [];
    int scalar /* keep with scalar */;
    int[] vector;

    @Target(ElementType.TYPE_USE)
    @interface Mark {
    }
}
