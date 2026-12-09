# Implementation overview

The 2π Code Humanizer for Java reads Java with javac and its own source model, and checks and repairs files with the
rule engine, through the `2pih4j` command and the Gradle plugin.

## Build

- Gradle 9.9.1 with Kotlin DSL build scripts; compilation uses a JDK 25 toolchain.
- `annotations` compiles to Java 8 bytecode. `syntax`, `engine`, `cli`, and the Gradle plugin target Java 17.
  The conformance harness and Java 25 syntax tests use JDK 25. Packaged JVM checks run on JDK 17 by default.
- Tests use JUnit Jupiter 6.1.3 and AssertJ, without a mocking framework.
- `cli` also builds a standalone `2pih4j` executable with GraalVM 25 Native Image, compressed with UPX. Its
  reachability metadata comes from runs of every command under GraalVM's tracing agent (`nativeMetadata`), and
  `nativeProcessTest` runs the packaged-command tests against it. The Linux x86-64 build has passed the packaged-command tests. Both tasks are explicit gates, outside `check`.

## Conformance harness

The `conformance` project runs a transform and checkers over a pinned corpus: open-source projects in two tiers,
The 2π Code Humanizer's own sources, and feature fixtures. For each file it enforces invariants I1 to I8:
- unchanged bytes when nothing changes;
- reparse;
- idempotence;
- encoding;
- line endings;
- the same javac parse tree;
- surviving comments;
- no crash.

Calibration transforms and a mutation transform measure the invariants' false failures and missed detections. The
engine's runs check the invariants and report the engine's own findings before and after repair; stress runs repair
with tiny line limits and from flattened inputs. See the [design](../specs/evaluation-harness.md) and
the [harness guide](../harness-guide.md).

## Annotations

The `annotations` project owns two dependency-light import-policy annotations in package
`com.twopiexpressions.humanizer.java.annotations`. Their API exists separately so libraries may publish the policy without
depending on the formatter. The formatter does not recognize them yet: that needs semantic type resolution, and the current
syntax-only import processor does not satisfy it.

## Java source model

The foundation is javac's parser with a gap layer that reads the text javac does not position; the
[technology choice](../specs/technology-choice.md) explains why. The layer is the Gradle project `syntax` and is specified in the [Java source model design](../specs/source-model.md).
- **Main code.** Java 17, with no dependency beyond the JDK. `Syntax.read` turns a file into a `SourceModel`:
  - javac's tree;
  - the elements, nested by their spans;
  - every token, with its owner and role;
  - edits at token boundaries, which give a new model.

  A file that javac rejects, or that fails one of the layer's self-checks, is declined with the reason.
- **Harness components.** The transform `gap-roundtrip`, the checker `multiline-body-braces`, and its repair
  `gap-braces`, run by the tasks `syntaxCore` and `syntaxExtended`.
- **Tests.** Gate tests for source positions and for type attribution of the import-policy annotations, and a fixture
  for each known javac quirk.

The layer passes every gate and declines no corpus file. It holds no formatting rule beyond `multiline-body-braces`,
which shows the editing; the rules are in the engine.

## Rule engine

The project `engine` checks and repairs files with the formatting contract's rules, on the gap layer.

**How it works.**
- **Rules.** A rule reports findings, each with the edits that repair it, or none.
- **Repair.** It applies one rule's edits per pass and reads the result again. It stops when nothing is left to
  repair, and treats a cycle, a pass that does not settle, or an invalid result as a defect.
- **Configuration.** It covers the contract's options, listed in the
  [rule engine design](../specs/rule-engine.md#configuration).

- **Findings.** Each finding has an explanation: why its rule exists and what to do, for people and agents.
- **Regions left unformatted.** `@formatter:off` and `@formatter:on` comments mark lines that no rule touches.

**What it holds.**
- **Rules.** One design per rule group, E1 to E8, under [`docs/specs`](../specs/README.md):
  - whitespace, and the spaces around `//`;
  - block layout and indentation, the three forms of a block's content, blank lines, and member separation;
  - continuation keywords, opening delimiters, and the brace after a type list;
  - lists and statements, numbers aligned in packed lists and in lists with one number per line, and key-value
    lists such as the arguments of `Map.of` or the literal-keyed pairs that end any argument list or array;
  - continuation lines, operators that begin the lines they continue, and parentheses around a `return` expression
    or an assigned value that spans lines;
  - trailing commas of multi-line array initializers and enum constants, required by default;
  - long lines, including comment moves, exemptions, and outer operator breaks that keep short literal terms
    with the next operand when they fit;
  - comment reflow, which rewraps the prose of a long comment line between words and keeps code examples,
    commented-out code, structure and directives, naming the reason;
  - braces, modifiers, annotations, declarations, imports, overloads, and file contents;
  - documentation comments: their shape, required tags, prose block-tag layout in `/** */`, and conversion between
    `/** */` and `///` on demand.
- **Code statistics.** Line lengths, outliers, the shortest feasible limit, and the automatic limit.
- **Harness components.** The checker `humanizer` and its repair `humanizer-repair`, run by the tasks `engineCore` and
  `engineExtended`, and the stress runs.
- **Comment reflow.** Wraps long lines while keeping existing paragraph structure, headings and tag order.
  [Comments and Javadoc design](../specs/comments-and-javadoc.md#general-text) ·
  [Comment reflow](../specs/comment-reflow.md)

**Front ends.** The `2pih4j` command (`cli`) checks and repairs files and directories, in place or under another
directory, with reports for people and agents. It runs on a JDK 17 or newer, or as the native executable without
one. The Gradle plugin `com.2pi-expressions.humanizer.java` (`gradle-plugin`) runs it in a build. [Using the 2π Code Humanizer](../usage.md) says how to use them in another project. The edge-case samples
under `samples/` test them. The Gradle `humanizerSkill` task installs or refreshes agent instructions using the Java
project's check configuration. Gradle also provides initialization, statistics, and reference tasks. The four
source tasks share maintained Java source selection and exclude the build directory by default. Maven builds can
use the standalone command to check their Java source.
