# Design decisions

The decisions that shape the Java implementation as a whole. Each design under [specs/](specs/README.md) adds its own; the
[formatting contract](formatting-contract.md) states the rules.

## Reading Java

- **javac is the parser.** Java is parsed with javac's public tree API, without attribution and without a class path.
  javac is the reference compiler, so no second parser library is added. Why javac, rather than another parser, is in
  the [technology choice](specs/technology-choice.md).
- **The gap layer reads the rest.** The `syntax` project reads only the text javac does not position, the gaps
  between the spans of javac's elements: it knows what each kind of element's gaps may hold, and recognizes javac's
  quirks as named alternatives. Edits apply to the original text, so text that is not edited is never printed again.
  See the [Java source model design](specs/source-model.md).
- **No substitution before parsing.** No text is replaced before parsing to work around the parser: a fixed
  substitute can collide with a name in the file, and one that never occurs in it may not compile as the original
  does.
- **One file at a time.** A file is checked and repaired without the other files of its project and without a class
  path. Formatting needs no types; a rule that does, such as one that recognizes the import-policy annotations, uses
  javac's attribution with a class path that a front end provides.
- **Declines are rare and reported.** Fewer than 1 in 10,000 real project files may be declined, and the aim is none.
  Every declined file is reported with its reason, and never formatted.
- **Rules are written once,** for the one source model.

## Java versions

- **Source.** Java up to 25 is checked. javac reads source levels only up to its own version, so the oldest checkable
  source level with javac 25 is Java 8, and a front end runs the engine on a JDK at least as new as the source level:
  the Gradle plugin chooses a Java 25 worker whenever the Gradle JVM is older than 25.
- **Bytecode.** `annotations` targets Java 8, so that any code base can use it. `syntax`, `engine`, `cli`, and the
  Gradle plugin target Java 17, which Gradle 9 runs on. The conformance harness and the ordinary contributor
  build use JDK 25. The packaged-command tests also run with a Java 17 toolchain.
- **Build.** Gradle 9.9.1, with a JDK 25 toolchain for compilation.

## Acceptance

An implementation is judged on its own terms, against a pinned corpus of open-source projects written in differing
styles, the project's own sources, and feature fixtures. A run fails only on a hard failure:
- an invariant violation: unchanged bytes when nothing changes, reparse, idempotence, encoding, line endings, the same
  javac parse tree, surviving comments, or a crash;
- a repairable violation that the implementation's own repair leaves behind.

Stress runs repair with tiny line limits and from flattened inputs, and must fail only in the ways a rule reports.
The [evaluation harness design](specs/evaluation-harness.md) has the details, and the
[harness guide](harness-guide.md) how to run it.

The ordinary `check` uses the retained fixtures. Developers can opt into a separate, read-only corpus of Java
projects they select. That corpus exercises repair and its preservation invariants. A supported, javac-parsed input
can contain layout findings. A refusal or invariant failure on that input fails the local run. Reports include
aggregate counts only. [Run the local corpus](harness-guide.md#test-local-projects)

## Front ends and settings

- **Front ends.** The `2pih4j` command and the Gradle plugin share one runner, so that they cannot drift apart. A Maven
  plugin and an IntelliJ extension are possible later front ends. See the [front ends design](specs/front-ends.md).
- **Settings.** Every option the command line takes can also be given in a settings file, with the same names and
  values: a `.properties` file, or YAML. The [configuration reference](usage.md#settings) lists them.
- **Line length.** Code statistics report how a code base uses line length and choose the maximum line length
  automatically; see the [formatting contract](formatting-contract.md#code-statistics).
