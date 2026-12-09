package p;

import java.io.IOException;
import java.io.Reader;
import java.io.Serializable;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

/** Rare but valid syntax: declarators, casts, references, empty statements, labels, and literals. */
class RareSyntax<X extends Comparable<? super X> & Serializable> {
    ;;

    int legacy[] = {1, 2, };
    transient volatile int counter;
    Object cast = (Runnable & Serializable) () -> {
    };
    List<String> anonymous = new ArrayList<>() {
    };
    IntFunction<String[]> constructor = String[]::new;
    Function<int[], Object> cloner = int[]::clone;
    Runnable superReference = super::hashCode;
    Function<Integer, Function<Integer, Integer>> curried = x -> y -> x + y;
    Object literals = new Object[] {0x1.8p1, 0b1010_1010, 1_000L, '\'', "\0\t\"", 1e-3f};
    @Defaults(values = {1, 2, }) int annotated;

    static {
    }

    {
    }

    int legacyMethod()[] {
        return null;
    }

    strictfp synchronized void statements(boolean b, Reader r) throws IOException {
        Inner inner = this.new Inner();
        List<String> empty = Collections.<String>emptyList();
        this.<String>generic();
        outer:
        for (;;) {
            break outer;
        }
        ;;
        if (b) ; else ;
        do ; while (b);
        for (int i = 0, j = 0; i < j; i++, j--) ;
        assert counter >= 0 : "negative";
        synchronized (this) {
        }
        try (r; var s = new StringReader(""); ) {
        } catch (IOException | RuntimeException e) {
        } finally {
        }
    }

    <Y> void generic() {
    }

    class Inner {
        Object outer = RareSyntax.this;
    }

    enum Constants {
        A {
        },
        B(1),
        ;

        Constants() {
        }

        Constants(int x) {
        }
    }

    @interface Defaults {
        int[] values() default {};

        Deprecated deprecated() default @Deprecated;

        String text() default "x";
    }
}
