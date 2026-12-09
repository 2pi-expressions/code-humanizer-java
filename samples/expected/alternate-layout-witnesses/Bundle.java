/**
 * Collects items and their count.
 *
 * @param <T> item type
 * @param items grouped items
 */
record Bundle<T>(
    @Details(label = "items", count = 2) java.util.List<T> items,
    int count
) {
    /**
     * Validates the count.
     */
    Bundle {
        if (count < 0) {
            throw new IllegalArgumentException();
        }
    }
}

/**
 * Provides an empty result.
 */
record EmptyResult() {}

@java.lang.annotation.Target(
    java.lang.annotation.ElementType.RECORD_COMPONENT
)
@interface Details {
    String label();
    int count();
}

class MixedMargins {
    /* A note
       on two lines. */ /** Field description. */ int value;
}

/// A trailing document at the end of the file.
