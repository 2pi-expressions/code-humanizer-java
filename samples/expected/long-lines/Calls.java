package samples.longlines;

/**
 * Long lines open blocks, outermost and rightmost
 * first; operators break last.
 */
class Calls {
    void m() {
        String result = combine(
            first(alpha, beta),
            second(gamma, delta)
        );
        if (isReady()) {
            run(alphabet, betamax, gamma);
        }
        String text = "a string literal much too long to fit any line";
        java.util.function.Function<
            String, String
        > f = value -> value.trim().toLowerCase();
        // No block: parentheses, then operators.
        boolean ready = (
            alphabet && betamax
            || gammaray && delta
        );
        int total = (
            alphabet + betamax - gammaray
            + delta
        );
    }
    
    @SuppressWarnings({ "unchecked", "rawtypes" })
    @Deprecated
    public void annotated() {
    }
}
