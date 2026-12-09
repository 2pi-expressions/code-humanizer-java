record Parcel(int count, int capacity) {
    /**
     * The remaining capacity.
     */
    int remaining() {
        return capacity - count;
    }

    /**
     * Whether all space is used.
     */
    boolean full() {
        return remaining() == 0;
    }
}
