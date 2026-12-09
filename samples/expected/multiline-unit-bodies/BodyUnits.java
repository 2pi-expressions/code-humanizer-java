class BodyUnits {
    void method(boolean again) {
        do {
            work();
            work();
        }
        while (again);

        try {
            work();
            work();
        }
        finally {
            work();
            work();
        }

        use(() -> { work(); work(); },
            again);

        @Wrapped(@Marker(
            "local"
        ))
        class Local {
            int one;
            int two;
        }
    }

    void work() { }
    void use(Runnable task, boolean enabled) { }

    @interface Wrapped {
        Marker value();
    }

    @interface Marker {
        String value();
    }
}
