class BodyReferences {
    int[] batch(boolean retry) {
        return retry
                ? new int[] {
                    1, 2
                }
                : new int[] {
                    3, 4
                };
    }

    int describe(int count) {
        return switch (count) {
            case 1 -> 7;
            default -> 0;
        };
    }

    Runnable callback(int size) {
        return new Runnable() {
            @Override
            public void run() {
                System.out.println(size);
            }
        };
    }
}
