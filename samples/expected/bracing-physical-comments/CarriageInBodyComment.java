class CarriageInBodyComment {
    int verify(boolean one, boolean two) {
        int changes = 0;
        if (one && !two) { /* next phase           keeps its original line boundary */ changes++;
        }
        if (two) {
            while (changes > 0) {
                changes--\u003b
            }
        }
        if (!one) {
            if (two) {
                changes++;
            }
        }
        return changes;
    }
}
