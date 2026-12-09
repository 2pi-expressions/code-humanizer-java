class OpenArrays {
    int[][] numbers = {
        {
            1,
            2
        }, {
            3,
            4
        }
    };

    int[][] nested = {
        {
            8,
            9
        }
    };

    void record() {
        var task = (Runnable) () -> {
            accept(
                1,
                2);
        };
        task.run();
    }

    void accept(int a, int b) {}
}
