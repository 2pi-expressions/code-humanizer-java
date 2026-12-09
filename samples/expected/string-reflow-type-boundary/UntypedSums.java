// The source parser accepts these expressions before javac
// checks their types.
class UntypedSums {
    String left = (true + 2) + (
        " documentation for the first expected mismatch"
    );
    String right = (2 + false) + (
        " documentation for the second expected mismatch"
    );
}
