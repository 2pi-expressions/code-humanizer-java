class CaseCommentWidths {
    int guarded(int item) {
        return switch (item) {
            case 1 ->
                choose(item + 4); // the first branch has a special key
            default ->
                choose(item - 3); // all other branches use this key
        };
    }

    void labels(int item) {
        switch (item) {
            case 0:
                choose(item + 7); // this zero uses an external code
                break;
            default:
                choose(item);
                break;
        }
    }

    int choose(int item) { return item; }
}
