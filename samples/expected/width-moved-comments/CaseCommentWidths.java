class CaseCommentWidths {
    int guarded(int item) {
        return switch (item) {
            // the first branch has a special key
            case 1 ->
                choose(item + 4);

            // all other branches use this key
            default ->
                choose(item - 3);
        };
    }

    void labels(int item) {
        switch (item) {
            case 0:
                // this zero uses an external code
                choose(item + 7);
                break;
            default:
                choose(item);
                break;
        }
    }

    int choose(int item) { return item; }
}
