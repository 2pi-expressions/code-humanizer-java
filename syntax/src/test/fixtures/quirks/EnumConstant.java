/** Enum constants: javac adds a new expression to each, and starts a constant's body at its name. */
enum EnumConstant {
    PLAIN,
    EMPTY(),
    ARGUMENT(1),
    @Deprecated ANNOTATED(2),
    BODY {
        int value() {
            return 3;
        }
    },
    ARGUMENT_AND_BODY(4) {
        int value() {
            return 4;
        }
    };

    EnumConstant() {
    }

    EnumConstant(int ignored) {
    }

    int value() {
        return 0;
    }
}
