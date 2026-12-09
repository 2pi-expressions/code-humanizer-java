package samples.comments;

final class PlainRuns {

    /*
     * A block comment ends right above this run.
     */
    // A run that directly follows a block comment is a run of
    // its own, as this long line shows.
    int first;

    /* A one-line block comment directly above the run. */
    // A run that follows a one-line block comment is also read
    // as a run of its own here.
    int second;

    /// A run of three slashes directly above a run of two is a
    /// run of its own as well.
    // A run of two slashes is read apart from the three slashes
    // above it, as this shows.
    int third;

    /// Three slashes above four slashes start separate runs,
    /// which this line makes long.
    //// Four slashes start their own run below the three
    //// slashes, as this long line shows.
    int fourth;

    // A run whose indentation changes on the next line ends
    // there, as this long line shows.
      // A more indented line comment begins a run of its own
      // and is rewrapped on its own.
    int fifth;

    // $ ./gradlew humanizerRepair --changed=head --full-on=never
    // A shell command line keeps its layout while this long
    // prose line beside it is rewrapped.
    int sixth;

    // Supercalifragilisticexpialidociousandsomewhatlonger antidisestablishmentarianism
    int seventh;

    // See Foo#bar, Baz#qux, Map#get, List#add and Set#of for the details of each.
    int ninth;

    /*
       - A list item in a block comment without stars is
         followed by a less indented line,
     which therefore starts a paragraph of its own and is
     rewrapped apart from the item.
     */
    int eighth;

    int before; /*
       A block comment whose opening marker follows code keeps
       its first line, while this one is rewrapped.
     */

    /*
       A block comment whose closing marker is followed by code
       keeps its last line as it is written.
     */ int after;
}
