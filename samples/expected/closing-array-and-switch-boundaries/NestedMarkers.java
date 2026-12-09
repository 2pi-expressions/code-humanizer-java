class NestedMarkers {
    @interface Names {
        String[] value();
    }

    @Names({
        "short",
        "longer",
    })
    enum Code {
        CLASSIC(1),
        SPECIAL(2) { @Override int rank() { return 4; } },
        ;

        Code(int value) { this.value = value; }
        private final int value;

        int rank() { return value; }
    }

    int[] choose(Code value) {
        return switch (value) { /* keep preceding the affected cases */
            case CLASSIC -> new int[]{
                4,
                5,
            };
            case SPECIAL -> new int[]{
                Math.max(
                    2,
                    Math.max(1, 3)
                ), /* value finishes here */
            };
        };
    }

    int calculate() { // keep with method
        int count = 0; /* offset note */
        count++;
        return count;
    }
}
