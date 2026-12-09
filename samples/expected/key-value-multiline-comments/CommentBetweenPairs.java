import java.util.Map;

class CommentBetweenPairs {
    Map<String, String> settings(String status, String fallback) {
        return Map.of(
            "primary", /* set by the caller
                          and validated at submission */
                status, /* keep this note with the first pair
                                                                    when adding another */
            "secondary",
                fallback
        );
    }
}
