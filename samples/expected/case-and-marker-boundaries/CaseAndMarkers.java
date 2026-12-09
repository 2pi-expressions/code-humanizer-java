class CaseAndMarkers {
    String group(int value) {
        switch (value) {
            /* keep with selection */ case 1:
            note();
            case 2:
            note();
            break;
            default:
            return "other";
        }
        return select(
            select("""
                preserve all this text
                """ /* belongs to the literal */)
        );
    }

    void process(int total) {
        try {
            note();
        }
        /* no join across this comment */ catch (IllegalStateException caught) {
            note();
        } finally {
            note();
        }
    }

    void note() { }
    String select(String value) { return value; }
}
