class InlineContainers {
    @Deprecated
    void tick(int index) { index++; index--; }

    void process(
        int index,
                 int size) {
                     tick(index);
                     tick(size);
                 }

    Runnable callback = () -> { tick(1); tick(2); };

    Object[] reporters = new Object[] {
        (Runnable) () -> {
            tick(3);
            tick(4);
        },
        (Runnable) () -> {
            tick(5);
            tick(6);
        },
    };

    record Sample(int index, int size) { }
    enum Signal {
        START(1),
        PAUSE(2),
        STOP(
            3
        );

        Signal(int id) { }
    }
}
