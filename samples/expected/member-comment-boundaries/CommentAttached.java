class CommentAttached {
    int first() {
        return 0;
    }

    /* Annotation-related note on its own line
       that closes before the description. */ /** Describes this field. */ int afterComment;

    int second() {
        return 1;
    }

    /* This note and the next comment share a line. */ /** Describes the next member. */
    int afterInlineDoc;

    int third() {
        return 2;
    }

    /** Describes the fourth value. */
    int afterDoc;
}

enum Feature {
    AVAILABLE;
    private final String label = new String("available");

    /** Provides the label for this feature. */
    String label() {
        return label;
    }
}
