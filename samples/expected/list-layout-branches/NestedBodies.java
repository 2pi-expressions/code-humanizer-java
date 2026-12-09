class NestedBodies {
    int score(int value) {
        { value += 1; }
        { value += 2; }
        return switch (value) {
            case 1, 2 -> { yield 3; }
            case Integer.MAX_VALUE -> value;
            default -> 0;
        };
    }
}
