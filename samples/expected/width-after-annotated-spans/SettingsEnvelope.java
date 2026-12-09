class SettingsEnvelope {
    @interface Profile {
        String name();
        String mode();
    }
    @interface Layer {
        String value();
    }

    @Profile(
        name = "incoming", mode = "foreground"
    )
    @Layer("business-boundary")
    int change;

    @Profile(
        name = "outgoing", mode = "next"
    ) /* place of audit */ @Layer(
        "one-time"
    )
    int review;

    interface LowerPriorityFence {}
    interface HigherPriorityFence {}
    interface ProtectedSavepoint {}

    interface AllQueues
    extends
        LowerPriorityFence,
        HigherPriorityFence,
        ProtectedSavepoint {}

    enum QueueMode
    implements
        LowerPriorityFence,
        HigherPriorityFence,
        ProtectedSavepoint {
        ON_DEMAND
    }

    record State(int value)
    implements
        LowerPriorityFence,
        HigherPriorityFence,
        ProtectedSavepoint {}
}
