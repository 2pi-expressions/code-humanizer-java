class PlacementTable {
    static class Entry {
        Entry(Object... items) {}
    }

    Entry byPosition(Object item) {
        return new Entry(
              1, item,
             42, item,
            900, item
        );
    }

    Entry textRows(String item) {
        return new Entry(
            0,
            item,
            "left",
            null,
            "right",  item,
            "middle", item
        );
    }

    Entry numeric(Object item) {
        return new Entry(
            1L,
            item,
            2.0,
            item,
            3L, item,
            4L, item
        );
    }
}
