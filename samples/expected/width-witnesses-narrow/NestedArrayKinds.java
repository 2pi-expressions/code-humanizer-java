import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

class NestedArrayKinds {
    @Target(ElementType.TYPE_USE)
    @interface Dimension {
    }

    record Empty() {
        Empty() {
            final int base=0;
        }
    }

    int[][] @Dimension [] create(int size) @Dimension [] {
        var result=new int @Dimension [size][size] @Dimension [] @Dimension [];
        return (
            result
        );
    }

    void pending(
        int size
    ) {
        switch (
            size
        ) {
            case 1:
                final int first=1, spare @Dimension [] = { first };
                break;
            default:
                break;
        }
    }

    private int left[], right @Dimension [], across[][] = {{ 1 }};
}
