import java.util.List;

class ClosingGroups {
    int[][] singleRow = {{
        1, 2
    }};

    int[][] separateRows = {
        {
            3, 4
        },
        { 5, 6 }
    };

    int[][] notedRow = {
        {
            7, 8
        }, // The final row marks the end.
    };

    List<List<String>> labels() {
        return List.of(
            List.of(
                "start"
            ) /* final row */
        );
    }
}
