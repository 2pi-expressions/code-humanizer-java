class TypeBounds {
    <X, Y> void apply(X first, Y last) throws
        IllegalArgumentException,
        IllegalStateException,
        UnsupportedOperationException {}

    sealed interface Detail permits
        Footer,
        Header,
        Body { }
    final class Header implements Detail { }
    final class Body implements Detail { }
    final class Footer implements Detail { }
}
