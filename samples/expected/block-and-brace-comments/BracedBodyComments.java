class BracedBodyComments {
    void advance(boolean open, boolean retry) {
        if (open) { /* when a segment has been opened
                    in this transaction */ trace(); /* the first explanation */ /* the second explanation */
        } else {
            next();
        }

        if (open)
            trace(); /* the block comment belongs with trace */ else {
                next();
            }

        if (open)
            trace();
        // A note referring to the entire decision.
        else {
            next();
        }

        if (open)
            trace(); next();

        if (open) {
            trace(); /* This explanation belongs to the body. */
        }
        // This note belongs to the following call.
        next();

        switch (retry ? 1 : 0) {
            case 1:
                while (open) {
                    open = false;
                }
                break;
            default:
                while (retry)
                    retry = false; /* belongs to the switch arm */
        }
    }

    void trace() { }
    void next() { }
}
