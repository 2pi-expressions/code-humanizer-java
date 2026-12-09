class BodyForms {
    void loops(boolean allowed, int[] values) {
        while (allowed) note();
        while (allowed);
        while (allowed) {
            note();
        }
        while (allowed) {
            note(); // A note about the body.
        }
        for (int value : values) {
            note(value);
        }
        for (int index = 0; index < values.length; index++) {
            note(index);
        }
        do note(); while (allowed);
        do {
            note();
        } while (allowed);
        do {
            note();
        } while (allowed);
    }

    void branches(boolean allowed, boolean alternate) {
        if (allowed) note();
        if (allowed) {
            note();
        } else if (alternate) {
            note(1);
        } else {
            note(2);
        }

        if (allowed) {
            note();
        } else {
            note(1);
        }
        if (allowed)
            ; // A deliberate empty body.
        if (allowed) {
            note();
        } else
            ;

        if (allowed) {
            note(); /* First note. */ /* Second note. */
        } else {
            note(3);
        }

        if (allowed) {
            note(); /* Stay with the first statement.
                       The comment spans two lines. */
        } else {
            note(4);
        }

        if (allowed)
            note();
        // The following branch has a different purpose.
        else {
            note(5);
        }

        if (allowed)
            note(); /* Inline boundary. */ else {
            note(6);
        }

        if (allowed)
            note(); note(7);

        if (allowed) /* On the header's line. */ note(
            8);

        if (allowed) { /* The header's explanation
                        continues before the body. */ note(9);
        }

        while (allowed) {
            note();
        }

        // This note belongs with the next statement.
        note(10);
    }

    void nested(boolean allowed) {
        repeat: while (allowed)
            break repeat; // Keep this note outside a new block.
        complete: while (allowed) {
            break complete;
        }
        protectedBody: while (allowed) {
            synchronized (this) {
                break protectedBody;
            }
        }
    }

    void note(int... values) {}
}
