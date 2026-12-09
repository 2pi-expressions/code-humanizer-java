package samples.javadoc;

import java.io.IOException;

/**
 * Tags owed by documented declarations; missing ones are reported, never written.
 *
 * @param <T> the element type
 */
class Tags<T, U> {
    /**
     * Reads.
     *
     * @param path where
     */
    private <V> V read(String path, int size) throws IOException {
        return null;
    }
    
    /**
     * {@inheritDoc}
     */
    public String describe(int depth) {
        return "";
    }
    
    @Override
    public boolean equals(Object other) {
        return false;
    }
    
    /**
     * A point.
     *
     * @param x across
     */
    record Point(int x, int y) {
    }
    
    void undocumented(int a) {
    }
}
