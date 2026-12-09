class IndentationEdges {
    void check(boolean ready) {
        do
            note();
        while (ready);

        Object value = new Object()
        {
            final int count = 0;
        };

        int size = switch (
            value.hashCode()
        ) {
                case 0 -> {
                    yield 1;
                }
                default -> 0;
        };
    }

    void note() {}
}
