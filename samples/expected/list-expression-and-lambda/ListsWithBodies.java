class ListsWithBodies {
    void run() {
        use(
            () -> {
                ready();
                start();
            }
            , 2
        );
    }
    void use(Runnable operation, int count) {}
    void ready() {}
    void start() {}
    int[] values = {
        -3 + 8, 14, 22,
        4, 8, 12
    };
}
