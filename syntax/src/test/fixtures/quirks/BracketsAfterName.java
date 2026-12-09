/** Brackets after a name: javac's array type spans the name and, for a method, its parameters. */
class BracketsAfterName {
    int legacy[] = {1, 2};
    int grid[][];

    int legacyMethod(int a, int b)[] {
        return new int[] {a, b};
    }
}
