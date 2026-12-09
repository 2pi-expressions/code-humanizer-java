class OverloadComments {
    void load() { apply(0); } // the default operation

    private int status;

    void load(int retries) { apply(retries); }

    void apply(int retries) {
        status = retries;
    }
}
