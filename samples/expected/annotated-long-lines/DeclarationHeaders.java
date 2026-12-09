import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

abstract class DeclarationHeaders {
    @Label("used by the outbound notification queue")
    @Deprecated
    @SuppressWarnings(
        { "deprecation", "removal", "preview" }
    )
    abstract void refreshNotificationDeliveryRules();

    /* requirement retained on the same declaration */
    @Deprecated
    @Label(
        "shutdown only"
    )
    abstract void shutdown();

    abstract void copy() throws
        IOException,
        IllegalArgumentException,
        IllegalStateException;

    @Target(ElementType.METHOD)
    @interface Label { String value(); }

    interface StorageGateway
    extends
        AutoCloseable,
        java.io.Serializable,
        java.util.function.IntSupplier
    {}
}
