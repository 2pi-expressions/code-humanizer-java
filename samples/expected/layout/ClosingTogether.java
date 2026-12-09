package samples.layout;

import java.util.ArrayList;
import java.util.List;

/**
 * Blocks opened on one line close together on one line (guideline 3).
 */
class ClosingTogether {
    int[][] grid = {{
        1,
    }};
    
    List<String> names = new ArrayList<>() {{
        add("a");
    }};
    
    void m() {
        run(
            a,
            map(
                1
            )
        );
        run(
            map(
                1
            ),
            2
        );
        run(() -> {
            go();
        });
    }
}
