class ProtectedReflow {
    String value = use(
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        + /* Keep this join. */ "\n"
    );

    String use(String value) {
        return value;
    }
}
