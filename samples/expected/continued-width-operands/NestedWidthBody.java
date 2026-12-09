class NestedWidthBody {
    void run(
        boolean firstCondition, boolean secondCondition
    ) {
        use(
            () -> {
                if (
                    firstCondition && secondCondition
                ) {
                    workAfterLongName();
                }
        });
    }

    void use(Runnable action) { }
    void workAfterLongName() { }
}
