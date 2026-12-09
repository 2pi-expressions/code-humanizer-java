@interface Describes {
    Class<?> value();
}

/**
 * A record with its name repeated above the declaration.
 *
 * @param <V> the archived value type
 * @param group the group that retained the value
 */
@Describes(RecurringName.class)
record RecurringName<V>(String group, V value) {}
