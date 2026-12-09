package samples.javadoc;

/**
 * One-line comments are spread over three lines.
 */
class Shapes {
    /**
     * Decorative asterisks are not text.
     */
    int stars;
    
    /**
     * Lines without asterisks get them.
     * @return nothing
     */
    int starless() {
        return 0;
    }
    
    /**
     * Text on the opening line,
     * a margin written as two asterisks:
     *
     * and preformatted text that keeps its spacing:
     * <pre>
     *   go(  1,   2);
     * </pre>
     * and text on the closing line.
     */
    void mixed() {
    }
    
    /**/
    int notDocumentation;
}
