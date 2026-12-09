class SpacingOther {
    void capture(String s) {
        try {
            if (s.isEmpty()) throw new java.nio.file.NoSuchFileException(s);
            throw new java.io.FileNotFoundException(s);
        } catch (java.io.FileNotFoundException | java.nio.file.NoSuchFileException failure) {
            throw new IllegalStateException(failure);
        }
    }

    static void set(int[] a, int b) {
        for (int i = 0; i < b; i++) {
            a[i]++;
        }
    }

    static <T extends Runnable & AutoCloseable> void both(T kind) {}
}
