class EscapedDelimiters {
    int sum(int a, int b) {
        return a + b;
    }

    int escape() {
        return sum(\u000a 1,
            2
        );
    }

    int behindComment() {
        return sum( // This line comment ends at the escape.\u000a 1,
            2
        );
    }

    int samePhysicalLine() {
        return sum(
            sum(
                2, 5
            )\u000a, 7
        );
    }
}
