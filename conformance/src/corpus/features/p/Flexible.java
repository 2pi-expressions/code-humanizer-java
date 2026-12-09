package p;

/** A statement before the superclass constructor call (flexible constructor bodies). */
class Flexible {
    final int value;

    Flexible(int value) {
        if (value < 0) {
            throw new IllegalArgumentException("negative");
        }
        this.value = value;
        super();
    }
}
