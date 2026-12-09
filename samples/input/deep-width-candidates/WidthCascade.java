class WidthCascade {
    static long adjust(long input) {
        return input;
    }

    long check() {
        return adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + adjust(1_234_567_890_123_456L
            + 1L))))))))))))))))));
    }
}
