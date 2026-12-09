package samples.comments;

/**
 * Trailing comments that make lines too long.
 */
class TrailingComments {
    void m() {
        go(); // a remark that makes this line longer than sixty
        stop(); // short
        run(() -> {
            work();
        }); // a remark after the closers that makes it too long
        run(() -> { // why it runs, in a remark that is too long
            work();
        });
        go(alpha, run(() -> {
            work();
        }), // the closing remark, moved after the splits
            beta);
        go(); // a remark far too long to fit on a line of its own at any indentation here
    }
}
