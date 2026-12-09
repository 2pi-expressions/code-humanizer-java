class AnnotationsAtEdges {
    @interface Command { String value(); }
    @interface Setup { Command value(); }

    @Command(
        "compile"
    )
    void compile() { }

    @Deprecated
    @Command(
        "archive"
    )
    void archive() { }

    @Deprecated
    @Command(
        "publish"
    )
    void publish() { }

    @Setup(@Command(
        "flush"
    ))
    void flush() { }
}
