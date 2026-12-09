class BranchComments {
    void inspect(boolean first, boolean second) {
        if (first) {
            mark(); /* comment trails the first statement
                       and extends to the next line */
        } else {
            mark();
        }

        do {
            mark(); /* statement annotation
                       extends over the next line */
        } while (second);

        if (first) {
            mark();
        } else {
            mark();
        }

        retry: while (second)
            break retry; // explains the transfer
    }

    void mark() {}
}
