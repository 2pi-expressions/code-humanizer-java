class DocumentationWithEmptyMargin {
    /**
     * Formats a section.
     * @param format descriptions use the applicable names

     * @return the result
     */
    int format(int format) { return format; }

    /**
     * Formats a section.
     * @param value before
     * \u000a    *
     * @return the result
     */
    int withEscape(int value) { return value; }
}
