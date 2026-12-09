/**
 * Stores the reading and its labels.
 *
 * @param readings list of measured values
 */
record RecordHeader(
    java.util.Map<String, Integer @RecordHeader.Marker({1, 2}) []> readings,
    String @RecordHeader.Marker({5, 7}) ... label
) {
    @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
    @interface Marker { int[] value(); }
}
