package samples.returnparentheses;

import java.util.List;
import java.util.Optional;

/**
 * Return expressions that continue on lines of their own,
 * and return lines too long to fit.
 */
class Returns {

    boolean alphabetical;

    boolean betamaximum;

    boolean gammarays;

    boolean on;

    // Continuation lines become the parentheses' content.
    boolean all(boolean alpha, boolean beta, boolean c) {
        return (
            alpha
            && beta
            && c
        );
    }

    Optional<String> first(List<String> names) {
        return (
            names.stream()
            .filter(String::isEmpty)
            .findFirst()
        );
    }

    // Too long: a call breaks its own parentheses.
    String call(String alpha, String beta) {
        return String.join(
            ", ", alpha, beta, alpha, beta, alpha, beta
        );
    }

    // A call in an operand can stay on one line.
    boolean check(String text, int limit) {
        return (
            text.length() > limit
            || valid(text, limit + 1)
        );
    }

    String qualified(String namespace, String table) {
        return (
            String.valueOf(namespace)
            + '.' + String.valueOf(table)
        );
    }

    // Pack equal-precedence terms up to the line limit.
    boolean flags() {
        return (
            alphabetical && betamaximum && gammarays
            && on
        );
    }

    // Split at the outermost operator.
    boolean starts(String text, int limit, String prefix) {
        return (
            text.length() > limit
            && text.trim().startsWith(prefix)
        );
    }

    // Lines inside blocks of their own are left alone.
    Runnable later() {
        return () -> {
            check("x", 1);
        };
    }

    String joined(String alpha, String beta) {
        return String.join(
            ", ",
            alpha,
            beta
        );
    }

    // Parentheses already in place stay.
    boolean both(boolean alpha, boolean beta) {
        return (
            alpha
            && beta
        );
    }

    // Assigned values take the same parentheses.
    static final String MESSAGE = (
        "a message"
    );

    void assign(boolean alpha, boolean beta) {
        boolean all = (
            alpha
            && beta
        );
        // An operand that breaks: parentheses too.
        boolean ok = (
            (
                alphabetical && betamaximum && gammarays
                && alphabetical
            )
            || on
        );
    }

    boolean valid(String text, int limit) {
        return !text.isEmpty();
    }
}
