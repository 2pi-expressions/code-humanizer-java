class PseudoHeaders {
    void run(boolean ready, int[] values) {
        if
            (ready)
            work(1);
        else
            work(2);

        while
            (ready)
            work(3);

        for
            (int value : values)
            work(value);

        do
            work(5);
        while
            (ready);

        label:
        work(6);
    }

    void work(int value) {}
}
