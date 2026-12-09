class OverloadBoundaries {
    int total() { return count; }

    /* Preserve this note with the overload. */ int total(int extra) { return count + extra; }
    int count;

    int length() { return 0; }

    /**
     * Returns one measurement.
     *
     * @param scale the scale
     *
     * @return the scaled length
     */
    int length(int scale) { return scale; }

    int spare;
}
