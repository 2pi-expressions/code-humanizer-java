package p;

/* A block comment before the class. */
class Comments {
    // An own-line comment.
    int first = 1; // An end-of-line comment.
    int second = 2; //No space after the marker.
    int third = 3; // /path/like/text
    int fourth = 4; //* starts with a star
    /**/ int fifth = 5; /***/
    int sixth = /* inside */ 6; // after an inline block comment
    // ------------------------------------------------------------
    int call(int a, // first argument
        int b) { // second argument
        return a + b; // the sum
    }
}
