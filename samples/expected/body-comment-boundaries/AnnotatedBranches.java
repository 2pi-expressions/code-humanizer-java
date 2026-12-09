/* Leading note */// header
class AnnotatedBranches {
    int count(int remaining) {
        int total = 0;

        if (remaining > 0) /* short note */ total++;

        if (remaining > 1) { /*
             * Retain this spaced note.
             */ total--;
        }

        while (remaining > 0) {
            if (total > 1) remaining--; else remaining -= 2;
        }

        if (total > 1) {
            total-- ;
        } else {
            total++;
        }

        return total;
    }
}
