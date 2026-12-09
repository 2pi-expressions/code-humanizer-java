package p;

/** Implicitly typed lambda parameters in a superclass constructor call; the superclass is in another file. */
class LambdaInSuper extends LambdaBase {
    LambdaInSuper(Object source, int skip) {
        super(source, c -> c == skip);
    }

    LambdaInSuper(Object source) {
        super(source, (c) -> c == 0);
    }
}
