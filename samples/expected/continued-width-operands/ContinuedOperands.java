class ContinuedOperands {
    boolean evaluate(boolean enabled) {
        return enabled
            && firstContribution
                + secondContribution
                + thirdContribution
                + fourthContribution
                > 0;
    }

    int firstContribution = 1;
    int secondContribution = 2;
    int thirdContribution = 3;
    int fourthContribution = 4;
}
