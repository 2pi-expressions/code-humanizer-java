class TranslatedWidth {
    int choose(int count,
               int firstAdjustment,
               int secondAdjustment) {
        return (
            count \u000a + firstAdjustment
            + secondAdjustment
        );
    }

    String attach(String first, String last) {
        return (
            first + /* Delimiter. */ ':' + last
            + last + last
        );
    }

    String keep(String first, String last) {
        return (
            first
            + ':' /* Keep the colon attached. */
            + last + last
        );
    }

    void run(boolean enabled) {
        if (
            enabled
        ) /* Keep with the header. */ accept(
            "one", "two", "three", "four"
        );
    }

    @Deprecated /* Keep with the annotation. */ int value;

    void accept(String... values) {}
}

class Delivery /* Keep with the header. */ implements First, Second, Third {}

interface First {}
interface Second {}
interface Third {}
