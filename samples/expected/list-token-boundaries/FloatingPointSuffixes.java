class FloatingPointSuffixes {
    int smallestInt = - /* keep the sign */ 2_147_483_648;
    long smallestLong = -9_223_372_036_854_775_808L;

    double[] ratio = {
             2F,
           3e5D,
        -0x1p2F,
         0x1P3D,
          0x8d,
          0X7F,
          0x10L,
    };

    double[] contrasts = {
        +2,
        -3,
        -  /* keep with the offset */ 4,
        5,
    };
}
