class AnnotationComments {
    @interface ToolName { String value(); }

    @Deprecated /* definition stays attached */ @ToolName("short")
    int number(int value) {
        int first = Math.max(1, value);
        /* The fallback is deliberate. */
        // choose between the two limits
        int second = Math.min(3, value);
        if (first > second) {
            // a fallback for the stated interval
            return second;
        }
        return first;
    }
}
