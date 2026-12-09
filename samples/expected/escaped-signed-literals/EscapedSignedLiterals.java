class EscapedSignedLiterals {
    int sign = \u002d /* sign */ 2_147_483_648;
    int digit = - /* first digit */ \u0032147483648;
    int trivia = -\u0020\u002f\u002a separator \u002a\u002f\u00202147483648;
    long suffix = - 9_223_372_036_854_775_808\u006c;
    long asciiSuffix = - 15L;
    int radix = -0x1_000;
    double exponent = -1.3e-4;
    String quoted = \u0022-\u0022;
}
