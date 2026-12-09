class ParagraphBoundaries {
    /**
     * A declaration with several parts.
     */
    int open, closed;
    
    /**
     * An upper bound.
     */
    int limit;
    
    String configure(boolean available) {
        int offset = 2;
        // These alternatives belong together.
        String value = (
            available
            ? "available"
            : "unavailable"
        );
        int next = offset + 1;
        
        return (
            "offset="
            + next
            + """
            source characters stay in this string
            after the closing text delimiter
            """
        );
    }
}
