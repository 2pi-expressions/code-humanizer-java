class Notification {
    /// The source of the notification.
    String sender;

    String recipient;

    /**
     * The display text supplied by the caller.
     */

    String message;

    interface Status {
        int SENT = 1;

        /// The notification has not yet been sent.
        int PENDING = 0;
    }
}
