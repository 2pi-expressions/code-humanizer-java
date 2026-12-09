class CommentPlacement {
    void inspect(int code, int fallback) {
        // Keep the setup local to this report.
        switch (code) {
            case 1:
                // Send this report first.
                record(fallback + code);
                break;
            default:
                break;
        }
    }

    void init() {
        // This entry is the start of a new list.
        record(1);
        record(2);
    }

    void update(boolean changed) {
        record(3);

        // Retain this note with the second call.
        record(4);
        if (changed) { /* The dispatch log has a long description that cannot fit under the opening marker. */
            record(5);
        }
        record(6); /* The note on this action deliberately extends
                      across more than one line. */
    }

    void record(int value) { }
}
