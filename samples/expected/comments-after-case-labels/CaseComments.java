class CaseComments {
    void arrows(int mode) {
        switch (mode) {
            case 1 ->
                // write the first result here
                updateCachedValue();
            default ->
                updateCachedValue();
        }
    }

    void colon(int mode) {
        switch (mode) {
            case 1:
                // use the value for mode one
                updateCachedValue();
                break;
            default:
                break;
        }
    }

    void updateCachedValue() { }
}
