package samples.numericalignment;

import java.util.List;

/**
 * Lists of numbers, packed or one to a line.
 */
class Numbers {

    // One number to a line: a column.
    long[] powers = {
           1L,
          10L,
         100L,
        1000L,
    };

    double[] weights = {
         0.5,
        12.25,
        -3,
    };

    List<Integer> sizes = List.of(
          16,
         256,
        4096
    );

    // Packed: columns.
    int[] table = {
           1, 22, 333,
        4444,  5,  66,
    };

    // Expressions are not numbers, and are not aligned.
    int[] factorials = {
        1,
        1 * 2,
        1 * 2 * 3,
    };
}
