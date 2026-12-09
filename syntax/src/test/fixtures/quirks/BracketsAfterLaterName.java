/**
 * Brackets after the name of a later variable in one declaration: its array type's span starts at the shared type, so
 * it contains the earlier variables.
 */
class BracketsAfterLaterName {
    int a, b[];
    int[] c, d[];
    int e, f[][];
    private static int g = 1, h[] = {};
    @Deprecated
    protected long k, l[];
    protected String[] r, s;
    protected String[] t, u[];

    void m() {
        int m = 1, n[] = {}, o;
        final int p, q[] = {1};
    }
}
