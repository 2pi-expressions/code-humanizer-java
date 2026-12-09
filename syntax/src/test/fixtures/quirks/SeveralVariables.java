/** Several variables in one declaration: javac starts each later variable at the shared type. */
class SeveralVariables {
    private int a = 1, b, c = 3;

    void m() {
        int x, y = 2;
        for (int i = 0, j = 10; i < j; i++, j--) {
            x = i;
        }
    }
}
