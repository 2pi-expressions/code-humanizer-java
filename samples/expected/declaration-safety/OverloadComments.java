class OverloadComments {
    void load() { apply(0); } // the default operation

    void load(int retries) { apply(retries); }

    private int status;

    void apply(int retries) {
        status = retries;
    }
}
