class AutomaticReflowLimits {
    String commented = use(
        "Keep the current settings.\n"
        + /* keep */ "You can resume.\n"
    );

    String unfittable = use(
        "Please review the notes about "
        + "electroencephalographerswhoworktogether"
        + " before you continue.\n"
    );

    String use(String value) {
        return value;
    }
}
