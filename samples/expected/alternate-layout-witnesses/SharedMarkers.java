class SharedMarkers {
    int[][] withComma = {{
        1
    }};
    
    int[][][] nested = {{{
        1
    }}};
    
    int sum(int left, int right) {
        return left + right;
    }
    
    int withComment() {
        return sum(
            sum(
                1, 2
            ) /* The second argument follows. */,
            3
        );
    }
    
    int withCommentBetweenClosers() {
        return sum(
            1,
            sum(
                2, 3
            ) /* Keep this comment. */
        );
    }
    
    int withTranslatedBreak() {
        return sum(\u000a sum(
            1, 2
        ),
            3
        );
    }
    
    int withTranslatedBreakBetweenClosers() {
        return sum(
            1,
            sum(
                2, 3
            )
        );
    }
    
    int withSplitOpeners() {
        return sum(
            1,
            sum(
                2, 3
            )
        );
    }
}
