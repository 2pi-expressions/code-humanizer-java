/**
 * Services used by the application.
 *
 * @uses java.util.spi.ToolProvider
 *     Finds tools by their name.
 *
 * @provides java.util.spi.ToolProvider
 *     Provides a report about available tools.
 */
module application.tools {
    uses java.util.spi.ToolProvider;
    provides java.util.spi.ToolProvider with application.ReportTool;
}
