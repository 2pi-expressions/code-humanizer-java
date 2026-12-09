class PackedNumbers {
    double[] fitting = {
         9.5, 1000.25,  1.0,
        43.0,    7.0,  12.125
    };

    double[] tooWide = {
        19.123456789123456, 8.0, 10.0,
        1234567890.0, 70.123456789123, 80.0
    };

    double[] negated = {
        1.0,
        -2.0,
        - /* belongs to the operand */ 3.0,
        +4.0
    };
}
