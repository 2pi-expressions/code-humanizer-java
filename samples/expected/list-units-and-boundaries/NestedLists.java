class NestedLists {
    void invoke() {
        use(() -> { step(); step(); }
        );
        use(
            () -> {
                step();
                step();
            },
            () -> {
            step();
            step();
        });
    }

    void use(Runnable... tasks) {}
    void step() {}
}

enum Choice {
    FIRST(
    new Object() {
        int value() {
            return 1;
        }
    }
),
    SECOND(null),
    ;

    Choice(Object value) {}
}

enum EmptyChoice { ;
    int count;
}
