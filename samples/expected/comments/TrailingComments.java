package samples.comments;

/**
 * Trailing comments that make lines too long.
 */
class TrailingComments {
    void m() {
        // a remark that makes this line longer than sixty
        go();
        stop(); // short
        
        // a remark after the closers that makes it too long
        run(() -> {
            work();
        });
        run(() -> {
            // why it runs, in a remark that is too long
            work();
        });
        go(
            alpha,
            
            // the closing remark, moved after the splits
            run(() -> {
                work();
            }),
            beta
        );
        go(); // a remark far too long to fit on a line of its own at any indentation here
    }
}
