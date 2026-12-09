enum Channel {
    PRIMARY /* the default channel */,
    BACKUP,
    FALLBACK {
        @Override
        int attempts() { return 2; }
    },
    ;

    int attempts() { return 1; }
}
