package fixture.archives;

/**
 * @param units the number of units for the delivery
 * @param files the archived filenames
 * @param <T> the file type
 */
public record Inventory<T>(
    @Deprecated int [] units,
    T... files
) {}
