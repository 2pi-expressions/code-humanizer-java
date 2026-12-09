package examples.linewidths;

/**
 * A short note with enough words to exceed the
 * configured width.
 * <pre> sample text on a single HTML line </pre>
 * $ java -jar batch-processor.jar --input pending-items --validate-only
 */
class DocumentationFloors {
    /// ```shell
    /// command with a long sequence of option values for testing
    /// ```
    void launch() { }

    /// ~~~text
    /// a long sequence inside an alternate fence remains literal
    /// ~~~
    void preview() { }

    /// A sample of freely wrappable comment
    /// text after the fence.
    /// Search only for INCOMING_READINGS_REQUIRING_MANUAL_CALIBRATION_BY_THE_LABORATORY in the catalogue.
    void report() { }

    String message = """
        a text block line keeps all its original characters and width
        """;
}
