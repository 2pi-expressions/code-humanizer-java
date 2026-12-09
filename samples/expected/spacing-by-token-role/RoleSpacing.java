class RoleSpacing<T extends Runnable & AutoCloseable> {
    final Runnable action = () -> {{ }};

    int select(int[] values, int position) {
        return switch (position) {
            case 1, 2 -> (int) values[position];
            default -> 0;
        };
    }

    boolean test(Object value) {
        return value instanceof String selected && !selected.isEmpty();
    }

    void dispatch(boolean ready) {
        assert ready : "must be ready";
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException failure) {
            throw failure;
        }
    }

    @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
    @interface Dimension {}

    void format(String @Dimension ... values) {}
}
