class ClosingComments {
    int callback(
        int x
    ) {
        return keep(
            adjust(
                alpha()
                + gamma()
            ) /* keep with adjust */);
    }

    int second(
        int x
    ) {
        return keep(
            adjust(
                alpha()
                + gamma()
            ) /* together */);
    }

    int keep(int x) {
        return x;
    }
    int adjust(
        int x
    ) {
        return x;
    }
    int alpha() {
        return 1;
    }
    int gamma() {
        return 2;
    }
}
