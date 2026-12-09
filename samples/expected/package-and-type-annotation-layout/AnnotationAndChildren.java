package example.gate;

import java.util.function.Supplier;

class AnnotationAndChildren {
    @interface Note { String value(); }

    @Note(
        "schedule notes"
    )
    static class Named {}

    interface Item { int size(); }

    Item make() {
        return new Item() {
            @Override public int size() {
                return 1;
        }
        };
    }

    int now() {
        return consume(1, 2,
            () -> {
                return make().size();
          });
    }

    int consume(int first, int next, Supplier<Integer> item) {
        return first + next + item.get();
    }
}
