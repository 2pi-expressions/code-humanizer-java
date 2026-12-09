class BoundedResources {
    interface LeftArchiveKey<T, U> {}
    interface RightArchiveKey<T> {}

    public static class Handle
    implements LeftArchiveKey<
        String, Integer
    >, RightArchiveKey<
        Handle
    > {}

    int parse() throws
        java.io.FileNotFoundException, java.io.UnsupportedEncodingException {
        return 1;
    }

    java.util.Map<String, Long> map() {
        return java.util.Map.<String, Long>of(
            "newest", 8L, "earliest", 4L
        );
    }
}
