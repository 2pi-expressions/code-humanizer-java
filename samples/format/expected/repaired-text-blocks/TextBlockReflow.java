public class TextBlockReflow {
    public static final String MESSAGE = (
        "Keep the current settings.\n"
        + "You can resume this operation tomorrow.\n"
    );

    public static final String COMPACT = "Save.\n" + "Retry.\n";
    public static final String CR_ONLY = "Review the entry." + '\r';

    public static final String SINGLE_LINE = """
        Please review the current settings.
        You can edit them before resuming.
        """;

    public static final String DETAILS = (
        "   Keep \"the quote\" and the line ending.\r\n"
        + "\n"
        + "  \"\"\"\"\"\"; path \\; \\u0041.  \n"
        + "   \n"
        + "Use the next field.\t\n"
        + "Keep this\rreturn, too.\n"
    );

    public static final String QUERY = (
        "SE" + "LECT name FROM accounts\n"
        + "    WHERE active = 1\n"
    );

    public static final String NO_LF = (
        "Save the changes.\n"
        + "Take a moment to check the form."
    );

    public static final String WIDE = (
        "This line has enough words to wrap across more than one" +
        " quoted fragment at the configured source width.\n"
    );

    public static final String TRAILING_UNICODE = (
        "Keep this space:\u2002"
        + "\n"
    );
}
