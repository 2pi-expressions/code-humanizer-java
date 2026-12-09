class AttachedOverloads {
    AttachedOverloads(int size) { } int size;
    AttachedOverloads() { }

    void copy() { }
    int copied;
    void copy(int amount) { } int untouched;

    void open() { }
    int version; void open(int flags) { }

    void close() { }

    /* Note that continues on another line,
       */ void close(int flags) { }
    int state;
}
