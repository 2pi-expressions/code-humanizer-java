class EmptyBodies {
    EmptyBodies() {}
    EmptyBodies(int configured) { /* Nothing to initialize. */ }

    static {}
    { /* Instance initialization is deferred. */ }

    enum Result {
        KNOWN, UNKNOWN
        ; ;;
        int code() { return ordinal(); }
    }

    void idle() {}

    void check(boolean condition) {
        if (condition) {}
        if (!condition); // This semicolon is the body.
        /* A multiline comment begins here
           and ends before these stray semicolons. */ ;;
        ; /* This note stays. */ ;
    }
}
;