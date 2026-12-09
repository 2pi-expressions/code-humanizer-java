public class ReflowValues {
    public static final String HELP = "Review the options:\r" + "\n" + "- enable the source width setting before checking a very long line\r" + "Save changes before exit\012";
    public static final String TAB = "north-western-peninsula\tmeasurements are recorded weekly before the weather changes";
    public static final String TAB_BOUNDARY = "periodic-northwestern-peninsular-observations\tmeasurements escalate";
    public static final String HYPHENS = "pancontinentalmeasurement-southernhemisphere-reportedweather";
    public static final String MATH = (2147483647 + 1) + " is the overflowed integer; " + ('A' + 'B') + " is the promoted character sum";
    public static final String NUMBERS = (4L + 1) + " sequence " + (0.1f + 0.2f) + " measurement " + (1.0 + 2.0) + " decimal " + true;
    public static final String RIGHT_TYPES = 1 + 2L + " items " + (1 + 2.5f) + " cm or " + (1 + 2.5d) + " cm in the second measurement";
    public static final String NESTED = 4 + (" steps of the process will appear in the completed report" + '.');
    public static final String TIMES = (2 * 3) + " intervals provide enough data to compare the devices";
    public static final String TRAILING_CR = "Return the cursor to the beginning of its line before updating the count\r";
    public static final String ESCAPES = "Spelled as \"quoted\", \\u0061 stays visible, \u00e9 and \uD83D\uDE00 are decoded, tabs\u0009 count, and spaces\s remain";
    public static final String CONTROLS = "After a backspace\b and a form feed\f, preserve the original record and its escaped \001 start and ASCII \u007f end markers.";
    public static final String GRAPHEMES = "A cafe\u0301 and its menu belong together\u00a0when the explanatory message is shown.";
    public static final String JOINERS = "A cafe\u0301|northwesternpeninsula should stay\u2060adjacent on this explanatory line.";
    public static final String INDENT = "The details are listed below after the initial description of the format:\n \t ";
    public static final String BULLET = "The previous source has a paragraph and ends with the next empty bullet:\n- ";
    public static final String ESCAPED_BREAK = "A line break follows" + '\u005cn' + "and then this line goes on for the rest of the message.";
    public static final String COMPACT = ("\u0061\u0062\u0063\u0064\u0065\u0066\u0067");
    public static final String SMALL = "\u0061\u0062\u0063\u0064\u0065\u0066\u0067";
    public static final String UNBREAKABLE = "xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx";
    public static final String PROTECTED = "This text belongs to the first notice " /* the reason for the separator */ + "- after the separator";
    public static final String TEXT_BLOCK = """
        The text block remains verbatim, including this very long line which is a sample output.
        """;

    public static String mix(int n) {
        return n + 1 + " steps were taken before the report was generated and sent to the reviewer";
    }

    public static String withNull() {
        return "The status line identifies which local configuration value defaults to " + null;
    }

    public static String receiver() {
        return "Use the published information to find the most recent request ID".substring(8);
    }

    public static String classify(String value) {
        return switch (value) {
            case "The settings for this source tree live in a checked-in configuration file" -> "configured";
            default -> "unknown";
        };
    }
}
