package p;

/** Unicode escapes, including ones that spell comment markers and a line feed inside a comment. */
class Escapes {
    char letter = 'A';
    int abc = 1; // a comment spelled with escapes
    String notEscape = "\\u002F\\u002F";
    /* a block comment closed by an escape */
    int after = 2;

    void hidden() {
        // the escape ends this comment\u000aint revealed = 3;
    }
}
