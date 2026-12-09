class InvalidAssignmentTargetWidth {
    void statements(
        int left, int right, int value, int increment
    ) {
        left + right = (
            value + increment
            + anotherLongVariableName
        );
    }

    int anotherLongVariableName = 42;
}
