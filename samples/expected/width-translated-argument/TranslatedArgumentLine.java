class TranslatedArgumentLine {
    void evaluate() {
        call(
            overlongFirstArgumentName, \u000a            overlongSecondArgumentName,
            minor
        );
    }

    int overlongFirstArgumentName;
    int overlongSecondArgumentName;
    int minor;
    void call(int first, int second, int third) { }
}
