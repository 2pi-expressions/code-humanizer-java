public class DocumentedGroups {
    /** The first and second limits. */
    public static final int FIRST = 1, SECOND = 2;

    /// The low and high marks, in a Markdown documentation comment.
    public static final int LOW = 3, HIGH = 4;

    /** Counts and their totals, documented together. */
    public int[] counts, totals[];

    // An ordinary comment documents nothing, so this group is split.
    int plain = 5, other = 6;
}
