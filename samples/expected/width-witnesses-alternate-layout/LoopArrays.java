class LoopArrays {
    void check() {
        int outside = 0, values[] = {
            2
        };
        for (
            int counter = 0,
            step[] = { 2 }; counter
            < step.length; counter++
        ) {
            values[counter] += step[
                counter
            ];
        }
        for (
            int from[] = { 1 },
            to[] = { 0 }; from[0]
            > to[0]; from[
                0
            ]--
        ) {
            values[0] += from[0];
        }
    }
}
