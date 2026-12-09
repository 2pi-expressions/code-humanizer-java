import java.io.Serializable;
import java.util.function.IntSupplier;

interface TypeLists extends
    Serializable,
    IntSupplier,
    Runnable
{

    default void load() throws
        IllegalArgumentException,
        IllegalStateException,
        UnsupportedOperationException
    {
        run();
    }
}
