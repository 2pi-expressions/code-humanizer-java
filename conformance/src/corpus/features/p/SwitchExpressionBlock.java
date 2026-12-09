package p;

/** Statements that end with a block at the end of a colon case in a switch expression. */
class SwitchExpressionBlock {
    int ifElse(int k, boolean b) {
        return switch (k) {
            case 1:
                if (b) {
                    yield 1;
                } else {
                    yield 2;
                }
            default:
                yield 3;
        };
    }

    int block(int k) {
        return switch (k) {
            case 1:
                {
                    yield 1;
                }
            default:
                yield 3;
        };
    }
}
