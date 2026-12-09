class CommentPlacement {
    void inspect(int code, int fallback) { // Keep the setup local to this report.
        switch (code) {
            case 1:
                record(fallback + code); // Send this report first.
                break;
            default:
                break;
        }
    }

    void init() { record(1); // This entry is the start of a new list.
        record(2);
    }

    void update(boolean changed) {
        record(3); record(4); // Retain this note with the second call.
        if (changed) { /* The dispatch log has a long description that cannot fit under the opening marker. */
            record(5);
        }
        record(6); /* The note on this action deliberately extends
                      across more than one line. */
    }

    void record(int value) { }
}
