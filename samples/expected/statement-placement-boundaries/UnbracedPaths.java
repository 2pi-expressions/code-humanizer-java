class UnbracedPaths {
    int total(int[] numbers, int limit) {
        int total = 0;
        if (limit == 0)
            total++;
        else if (limit < 0)
            total--;
        else
            total += limit;

        while (total < limit
            && limit > 1)
            total++;

        for (int number : numbers)
            total += number;

        return (
            total
            - limit
        );
    }
}
