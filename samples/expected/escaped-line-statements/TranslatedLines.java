class TranslatedLines {
    void run() {\u000a mark();\u000a mark();\u000a }

    void follow() {
        mark(); // comment ends here\u000a mark();
    }

    void ordinary() {
        mark();
        mark();
    }

    void partial() {
        mark();\u000a mark();
    }

    void mark() {}
}
