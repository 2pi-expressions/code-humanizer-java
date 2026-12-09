class DispatchComments {
    void dispatch() {
        // The caller has already validated the destination address.
        prepare();

        // An empty queue still records the delivery attempt.
        deliver();
        confirm(); /* Keep the explanation with the confirmation call,
                      even across physical lines. */
    }

    void prepare() {
    }

    void deliver() {
    }

    void confirm() {
    }
}
