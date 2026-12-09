class MarkersWithComments {
    int read(int value) {
        return wrap("""
            preserve this value
            """, value);
    }

    int parse(int value) {
        return source(
            source(
                source(
                    value
                ) /* attached to innermost result */
            )
        );
    }

    int one(int value) {
        return source(
            source(
            value
        ) /* keep this note */
        );
    }

    int source(int... terms) { return terms.length; }
    int wrap(String name, int id) { return id; }
}
