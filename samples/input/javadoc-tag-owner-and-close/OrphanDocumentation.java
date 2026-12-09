class OrphanDocumentation {
    final Runnable next = new Runnable()
        /**
         * An anonymous body has no documented name.
         *
         * @since 2 unchanged because javac attaches no documentation here
         */
        {
            public void run() {}
        };

    /** Documents the result.
     * @since 1*/
    int value() {
        return 1;
    }
}
