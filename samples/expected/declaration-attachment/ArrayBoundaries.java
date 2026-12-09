import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class ArrayBoundaries {
    @Target(ElementType.TYPE_USE)
    @interface Unit { }

    @Unit String scalar;
    @Unit String[] components;
    int sizes[ /* dimension note */ ];
    int[] lengths;
    int[][] first, second;
    int[] offsets
        [];
    int[][] special;

    void accept(String labels @Unit []) { }
}
