package samples.layout;

/**
 * The three forms of a block's content (guideline 2), accepted as they are, and one that is not.
 */
class Conditions {
    void accepted(boolean a, boolean b) {
        if (a && b) {
            run();
        }
        if (
            a && b
        ) {
            run();
        }
        if (
            a
            && b
        ) {
            run();
        }
        if (
            a
            && b
        ) {
            run();
        }
    }
    
    void repaired(boolean a, boolean b) {
        if (
            a
            && b
        ) {
            run();
        }
        while (
            a
            || b
        ) {
            run();
        }
        call(
            a,
            b
        );
    }
    
    void run() {
    }
}
