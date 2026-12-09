class CaseComments {
    void arrows(int mode) {
        switch (mode) {
            case 1 ->
                updateCachedValue(); // write the first result here
            default ->
                updateCachedValue();
        }
    }

    void colon(int mode) {
        switch (mode) {
            case 1:
                updateCachedValue(); // use the value for mode one
                break;
            default:
                break;
        }
    }

    void updateCachedValue() { }
}
