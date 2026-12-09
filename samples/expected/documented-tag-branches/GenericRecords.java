import java.util.Map;
import java.util.function.IntSupplier;

/**
 * One generic measurement.
 * @param <Item > the source material
 * @param coordinates the recorded positions from the entire original measurement grid
 * @see Map.Entry an individual item from the measurement
 * @since 2.5 when the audit trail became available
 */
record GenericRecords<Item>(Map<String, Item> coordinates, int count) { }

/**
 * A record without data.
 */
record EmptyRecord() { }

class Measurement implements IntSupplier {
    /**
     * New results always include a revision.
     * @since 3
     * @see "the printable paper catalogue"
     */
    final int version = 3;

    /**
     * Parent method defines its return value.
     */
    @java.lang.Override
    public int getAsInt() { return version; }
}
