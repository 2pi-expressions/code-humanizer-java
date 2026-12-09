class CompoundBodies {
    void choose(boolean allowed, int key) {
        if (allowed) { /* start the statement after
                        this two-line qualifier */ note();
        } else {
            switch (key) {
                default: note();
            }
        }

        if (allowed) {
            note()
                ;
        } else {
            try {
                note();
            } finally {
                note();
            }
        }
    }

    void note() {}
}
