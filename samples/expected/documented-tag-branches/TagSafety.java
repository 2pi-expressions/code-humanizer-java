import java.io.IOException;

class TagSafety {
    /**
     * Finds a station.
     * @param station <pre>use a space between the name and number</pre>
     * @return the station reference
     * @throws IOException when the address service requires maintenance
     */
    Object query(String station) throws IOException { return null; }

    /**
     * Stores the sequence.
     * @param <Type
     *     > the element kind
     * @param value a value with an {@link Object#toString() inline reference}
     * @return the archived identifier
     */
    <Type> Type store(Type value) { return value; }

    /**/ int fallback;
}
