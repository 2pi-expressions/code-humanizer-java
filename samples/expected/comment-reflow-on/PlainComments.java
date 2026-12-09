package samples.comments;

final class PlainComments {

    // A run of line comments is rewrapped when one of its lines
    // is too long, and the words that do not fit move to the
    // start of the next line,
    // since the long line ended in the middle of a phrase.
    int first;

    /*
     * A block comment with stars is rewrapped the same way,
     * keeping its margin and stars.
     */
    int second;

    /*
       A block comment without stars keeps its own indentation
       when its long lines are rewrapped.
     */
    int third;

    // - A list item in a line comment continues under its own
    //   text when it is too long.
    // - A short item.
    int fourth;

    // int commented = compute(first, second, third, fourth, and more arguments here);
    // return commented;
    int fifth;

    // Name      Value    Description of the column that makes this row too long
    // first     1        the first value
    int sixth;

    // noinspection unused because the inspection would otherwise flag this field forever
    int seventh;

    // see Foo.bar(x), Baz#qux(y), Quux.zap(z),
    // Map.ofEntries(entries) and ids_and_names.
    int eighth;

    // The value \u00e9 is written as a Unicode escape, so the comment keeps its spelling.
    int ninth;

    /* A block comment that shares its line with both of its markers stays as it is. */
    int tenth;
}
