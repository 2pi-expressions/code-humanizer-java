class SwitchCases {
    int number(String category) {
        return switch (category) {
            case "first" -> 1;
            case "second" -> 2;
            default -> 0; /* Default remains the last alternative. */
        };
    }

    int priority(int queued) {
        return switch (queued) {
            case 0 -> 0; /* Definitions below may change. */ case 1 -> 1;
            default -> 2;
        };
    }
}
