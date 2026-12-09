package p;

/** Receiver parameters followed by other parameters. */
class ReceiverParameter {
    void plain(ReceiverParameter this, int x) {
    }

    void annotated(@TypeUse ReceiverParameter this, int x) {
    }

    class Inner {
        Inner(ReceiverParameter ReceiverParameter.this, int x) {
        }
    }
}
