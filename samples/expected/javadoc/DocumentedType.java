import java.util.UUID;

/**
 * Something with a stable identifier.
 */
interface DocumentedType {
    /**
     * Returns the stable identifier.
     */
    UUID id();
}
