class Flattened {
    enum Choice { A, B,; }
    int n;
    { n = 1; } /* keep block comment together */
    int next() { return ++n; }
}
