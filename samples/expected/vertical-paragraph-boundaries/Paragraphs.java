class Paragraphs
implements java.io.Serializable,
Runnable {
    @Override
    public void run() {
        int source = 1;

        // This note belongs to the expression below.
        int total =
        source
        + 2;

        // This note belongs to the following call.
        sample(total);

        sample(
            total
        );
        sample(
            total
            + source
        );
        sample(source);

        switch (total) {
            case 0:
                sample(
                    total
                    + source
                );
                break;
            default:
                break;
        }
    }

    void sample(int value) {}
}
