class Records {
    /** A marker. */ enum Stage {
        FIRST(1) {
            @Override
            int number() { return 1; }
        },

        /** The following stage. */ SECOND(2);
        private final int index;

        Stage(int index) {
            this.index = index;
        }

        /** The stage's index. */
        int number() { return index; }
    }

    /** A small structure with state. */
    record State(
        int count,
        int result
    ) {
        State {
            /* Defaults are valid. */
        }

        /** Returns the count. */
        int observed() { return count; }

        /** Returns the result. */ int known() { return result; }
    }
}
