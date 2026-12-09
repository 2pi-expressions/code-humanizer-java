abstract class HeaderAlternatives {
    abstract void read()
    throws
        IllegalArgumentException,
        UnsupportedOperationException,
        IllegalStateException;

    sealed interface Node
    extends
        java.io.Serializable, java.lang.AutoCloseable
    permits Value, RepeatedValue {
    }

    abstract non-sealed class Value
    implements Node { }
    abstract non-sealed class RepeatedValue
    implements Node { }

    static final int[] IDS = {
        100_000,
        200_000,
        300_000,
        400_000,
        500_000,
        600_000,
    };

    @SuppressWarnings("deprecation") @Deprecated
    public abstract void discardObsoleteConfiguration();

    @SuppressWarnings("removal")
    public abstract void restore();
}
