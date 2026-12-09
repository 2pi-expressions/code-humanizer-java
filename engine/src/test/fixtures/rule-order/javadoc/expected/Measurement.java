class Measurement {
    /**
     * Returns the scaled total.
     * @param factor
     *     the scale factor
     *
     * @return
     *     the scaled total
     */
    int scaled(int factor) {
        return 7 * factor;
    }

    /**
     * Reads the raw unit count.
     * @return
     *     the unscaled count
     */
    int count() {
        return 7;
    }
}
