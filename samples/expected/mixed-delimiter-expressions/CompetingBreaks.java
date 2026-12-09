class CompetingBreaks {
    String label(
        int channel, String prefix, String suffix
    ) {
        final String descriptor = (
            "(" + prefix
            + ':' + normalized(channel, suffix) + ")"
        );
        String next = (
            descriptor
            + normalized(channel, prefix)
            + ":" + suffix
        );
        return channel > 0
        ? normalized(
            channel * channel + 173, next + suffix
        )
        : normalized(
            channel - 3, prefix + /* mark */ ':' + suffix
        );
    }

    boolean valid(Object candidate, int limit) {
        return (
            candidate instanceof String word
            && word.length() > limit
        )
        || (
            candidate instanceof Integer number
            && number * number > limit + limit
        );
    }

    int pick(int[] values, int channel, int fallback) {
        return values[
            Math.max(
                channel, /* this comment stays with the first term */
                fallback
            )
        ];
    }

    String normalized(int channel, String text) {
        return Integer.toString(channel) + text;
    }
}
