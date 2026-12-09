import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

class DeliveryLoop {
    void drain(IntSupplier next, IntConsumer deliver, boolean audit) {
        do {
            /* Keep this with the delivery. */ /* It reflects the original attempt. */
            deliver.accept(
                next.getAsInt()
            );
        } while (audit);

        if (audit)
            deliver.accept(
                next.getAsInt()
            ); // Reports an audited delivery.
        /* The other branch records no work. */
        else {
            deliver.accept(0);
        }
    }
}
