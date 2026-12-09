public class ReflowAuto {
    public static final String ENGLISH = (
        "Note: The record doesn't include a receipt for the" +
        " previous request, so please check again."
    );
    public static final String FRENCH = (
        "Veuillez vérifier les pièces jointes avant d'envoyer les" +
        " documents à votre collègue."
    );
    public static final String ARABIC = (
        "يرجى مراجعة المستندات القديمة قبل إرسال سجل الطلب إلى" +
        " زميلك لمزيد من المعلومات."
    );
    public static final String ROWS = (
        "  The previous result is available in the review" +
        " queue.\r\n" +
        "  Please allow a few minutes before retrying."
    );
    public static final String FORMAT = (
        "Please enter the value %s before confirming the request" +
        " with your department."
    );
    public static final String SQL = "select report name from available reports where the requested period is closed";
    public static final String MULTILINE_SQL = "SELECT requested display name\nFROM archived users with an active record";
    public static final String CONCAT_QUERY = "SELECT display_name FROM " + "the descriptive table that was created earlier for the current reporting period";
    public static final String SHELL = "echo open the report and verify that the balance matches the previous year";
    public static final String CODE = "transport.send(notification, destination) and record the final delivery status";
    public static final String JSON = "{\"status\":\"waiting for more information about the previous payment\"}";
    public static final String XML = "<notice>Please wait for confirmation from the billing department.</notice>";
    public static final String CONFIG = "owner: operations team for the west region\nstatus: waiting for next review";
    public static final String INDENTED = "notice heading for the report\r\n    This line is intentionally indented within the report.";
    public static final String TAB_INDENTED = "notice heading for the report\n\tThis line starts with a tab rather than a space.";
    public static final String UNCERTAIN_EXAMPLE_WITH_A_LONG_NAME = "Try again";
    public static final String IDENTIFIER_WITH_A_VERY_LONG_NAME = (
        "report_with_several_distinct_identifier_components"
    );
    public static final String PARAGRAPHS = (
        "The script output follows on the next line.\n" +
        "\n" +
        "It remains useful in a plain-text shell."
    );
    public static final String SEMICOLON = "return the result of the calculation to the waiting caller;";
    public static final String TEXT_BLOCK = """
        Expecting to keep a long source row here so that text block content stays as written
        """;
}
