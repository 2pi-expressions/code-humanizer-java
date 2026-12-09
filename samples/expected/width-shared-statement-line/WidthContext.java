class WidthContext {
    static final String description = "short";
    String combine(
        String prefix,
        String label,
        int first,
        int second
    ) {
        String code = prefix; code += label + first * second + " before validation";
        String state = label; state = "start " + code + label + " before leaving";
        return (
            state
            + prefix
            + label
        );
    }

    Object protect(
        int index
    ) {
        return java.util.List.of(/* preserve how values are selected */ call(index), index, description);
    }

    Object protectEnd(
        int index
    ) {
        return java.util.List.of(index, call(index), description /* keep this qualifier here */);
    }

    String call(
        int index
    ) {
        return (
            description
            + index
        );
    }
}
