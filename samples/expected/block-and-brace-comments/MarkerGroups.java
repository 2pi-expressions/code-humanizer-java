class MarkerGroups {
    static String span(String prefix) {
        return keep(
            select(
                keep(
                    prefix + "-" +
                    "suffix"
                )
            )
        );
    }

    static String together(String input) {
        return keep(
            select(
                input
            ) /* the selection is logged before being stored */
        );
    }

    static String text(String input) {
        return keep("""
            preserve the text block and its margin
            """);
    }

    static String preface(String input) {
        return keep(
            /* attached to input */ input +
            "suffix"
        );
    }

    static String keep(String item) { return item; }
    static String select(String item) { return item.strip(); }
}
