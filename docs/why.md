# Why a Java Code Humanizer

A consistent format has real benefits for Java teams. It keeps differences
between editors out of source control, makes patches easier to compare, and
can prevent merges from turning on formatting alone. We care about those
same things. Our choices start with what helps a person understand the code,
especially when they have more changes to review than time to read them.

## Keep the review focused on the change

A formatter that chooses one layout for everyone can be useful. Reapplying
it to a whole file can also change lines the author never touched. A first
reformat can make a large part of a repository look new in its history, and
even a small edit can reflow enough code to obscure the original change or
overlap with another branch. Whether that happens depends on the formatter,
the project, and how people apply it.
[Java style and formatter survey](status/style-survey.md)

Code Humanizer checks the layout the author chose. It keeps valid grouping
and alignment, repairs an issue where there is a clear fix, and explains
the finding when a person needs to make a decision. You can check whole
files or the lines touched by a change, from the CLI or a Gradle build. That
lets a project adopt the rules gradually and keeps formatting-only changes
near the work that prompted them. It also leaves authors room to show
the structure a reader needs to see.

## It reads Java the way the compiler does

The tool parses Java with javac's own parser, so it reads exactly what the compiler reads, Java 8 to 25,
including every quirk of javac's syntax tree. It adds no second parser that could disagree with the compiler, and
its edits apply to the original text, so text it does not change is never rewritten. A file javac cannot read is
reported and left alone. After
every repair the file is parsed again; a repair that does not settle, or that leaves an invalid file, is refused.

## Tested against a lot of real Java

A formatter that changes source files has to be trusted completely. Besides the unit tests of each rule and checked
examples of input and expected output for every behavior, the harness repairs:

- a core corpus of 1,706 files and an extended corpus of 12,641 files from pinned open-source projects written in
  differing styles, the tool's own source, and fixtures for the language's features up to Java 25;
- comment-stripped, decompiled and obfuscated code, whose layout no person chose; and
- the same files again at line limits of 40, 20 and 4 columns, and after flattening them onto as few lines as
  possible.

Each run checks that unchanged files stay byte for byte the same, that a repaired file parses to an equivalent
javac tree, keeps its comments, encoding and line endings, and does not change on a second repair. Any failure
blocks a change to the rules. The [harness guide](harness-guide.md) shows how to run it and read its reports.

## Where to go next

- [How Java Humanizer helps people read code](style.md) explains each layout choice in plain terms.
- The [formatting contract](formatting-contract.md) states every rule precisely.
- The [usage guide](usage.md) shows how to run a first check and preview a repair.
