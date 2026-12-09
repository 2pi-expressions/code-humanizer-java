public class DocumentedGroups {
    /**
     * The first and second limits.
     */
    public static final int FIRST = 1;

    /**
     * The first and second limits.
     */
    public static final int SECOND = 2;

    /// The low and high marks, in a Markdown documentation comment.
    public static final int LOW = 3;

    /// The low and high marks, in a Markdown documentation comment.
    public static final int HIGH = 4;

    /**
     * Counts and their totals, documented together.
     */
    public int[] counts;

    /**
     * Counts and their totals, documented together.
     */
    public int[][] totals;

    // An ordinary comment documents nothing, so this group is split.
    int plain = 5;

    int other = 6;
}
