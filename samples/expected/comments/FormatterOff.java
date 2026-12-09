package samples.comments;

/**
 * Formatter markers.
 */
class FormatterOff {
    // @formatter:off
    int[][] table = {
        {1,   0},
        {0,   1}
    };
      void kept( int a ){ go(a) ;}
    // @formatter:on
    void repaired(int a) { go(a); }
}
