class ConstructorShapes {
    ConstructorShapes() {}

    record WithCompact(int amount) {
        WithCompact {}
        int measure() {
            return amount;
        }
    }

    record WithExplicit(int amount) {
        WithExplicit(int amount) {
            this.amount = amount;
        }
    }

    enum Choice {
        FIRST(new Object());

        Choice(Object reference) {}
    }
}
