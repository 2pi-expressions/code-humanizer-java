class AnnotationComments {
    @interface ToolName { String value(); }

    @Deprecated /* definition stays attached */ @ToolName("short")
    int number(int value) {
        int first = Math.max(1, value);
        /* The fallback is deliberate. */
        int second = Math.min(3, value); // choose between the two limits
        if (first > second) {
            return second; // a fallback for the stated interval
        }
        return first;
    }
}
