import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class ArrayBoundaries {
    @Target(ElementType.TYPE_USE)
    @interface Unit { }

    @Unit String scalar, components[];
    int sizes[ /* dimension note */ ], lengths[];
    int first[][], second[][];
    int[] offsets
        [], special[];

    void accept(String labels @Unit []) { }
}
