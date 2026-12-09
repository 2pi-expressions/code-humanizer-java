package samples.layout;

import java.io.Closeable;
import java.io.IOException;

/** Type lists: on one line, compact, and spread, where the body's brace begins its own line. */
abstract class TypeLists implements Closeable, Iterable<String> {
}

abstract class Compact
implements
    Closeable,
    Iterable<
    String
> {
}

abstract class Spread implements
    Closeable,
    Iterable<
        String
    > {
    abstract void close()
        throws IOException,
        IllegalStateException;

    void open()
    throws
        IOException,
        IllegalStateException {
        run();
    }
}
