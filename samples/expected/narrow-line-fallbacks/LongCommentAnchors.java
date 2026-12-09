class LongCommentAnchors {
    String route(
        int index, String key
    ) {
        String path = "archive/" + key;
        switch (index) {
            case 1:
                return path; // Keep this path until the catalogue is rebuilt.
            default:
                return clean(
                    path
                ); // Only fallback labels need sanitization.
        }
    }

    String clean(String path) {
        return path.replace(
            "x", "!"
        ); // Deliberate marker, preserve next to clean.
    }

    String choose(
        String[] paths,
        int left,
        int right
    ) {
        return paths[
            Math.min(
                left + right,
                paths.length - 1
            )
        ];
    }

    void invoke(
        String prefix, String value
    ) {
        do {
            clean(
                prefix + value
                + "-temporary-output"
            );
        } while (
            prefix.length()
            > value.length()
        );
    }
}
