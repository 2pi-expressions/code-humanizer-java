interface EmptyStatements {
    ; ;

    default void waitForInput(boolean ready) {
        while (ready);
        do ; while (ready);
        marker: ;
        switch (1) {
            case 1:
                ;/* keep the explanation */
                break;
            default:
                break;
        }
    }
}
