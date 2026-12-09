enum Delivery {
    /**
     * Delivers each notification immediately.
     */
    IMMEDIATE,

    // Keeps a separate batch for each recipient.
    /**
     * Delivers notifications together.
     */
    @Deprecated
    BATCHED,
    SILENT,

    /// Delivers only the final notification.
    /// Duplicate notifications share a single delivery.
    LAST;

    /**
     * Returns the default delivery policy.
     */
    static Delivery preferred() {
        return IMMEDIATE;
    }
}
