class OverloadBoundaries {
    int total() { return count; }
    int count;

    /* Preserve this note with the overload. */ int total(int extra) { return count + extra; }

    int length() { return 0; }

    int spare;

    /**
     * Returns one measurement.
     *
     * @param scale the scale
     *
     * @return the scaled length
     */
    int length(int scale) { return scale; }
}
