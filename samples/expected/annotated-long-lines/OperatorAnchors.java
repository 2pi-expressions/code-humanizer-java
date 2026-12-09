class OperatorAnchors {
    String route(
        String organization,
        String location,
        long checkpoint
    ) {
        return (
            "#" + organization
            + /* preserve with organization */ '/'
            + location + ':' + checkpoint
        );
    }

    boolean choose(Object candidate, String root) {
        return (
            candidate instanceof String location
            && check(root, location)
            || (
                candidate instanceof Integer count
                && count > 2
            )
        );
    }

    int priority(boolean alert, int count, int retries) {
        return (
            alert ? count * retries + (retries << 2)
            : Math.max(count, retries) | (retries & 255)
        );
    }

    int repeat(int index) {
        for (int offset = 0; offset < index; offset++) {
            index = index * index + offset;
        }
        return index;
    }

    boolean check(String first, String second) {
        return first.equals(second);
    }
}
