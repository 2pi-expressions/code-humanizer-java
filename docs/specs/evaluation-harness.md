# Evaluation harness design

## Goal

Build the harness that decides whether a formatter implementation is acceptable. It runs a transform (a repair) and
checkers over a pinned corpus of differently styled open-source projects, the 2π Code Humanizer's own sources, and in-repo
feature fixtures. Any transform must meet hard invariants, and the repair must leave nothing that its own checker
calls repairable. Stress runs push the repair far beyond what real code asks of it.

The harness holds no formatter behavior of its own: the rule engine plugs in its checker `humanizer` and its repair
`humanizer-repair`. How to run it is in the
[harness guide](../harness-guide.md).

## Principles

- **A repair answers to its own checker.** A finding the checker calls repairable must not survive the repair. Only a
  defined set of conditions fails a run; the rest is reported.
- **No existing code is assumed valid.** Corpus projects are expected to have violations. The harness never requires
  the input to be clean, except the 2π Code Humanizer's own sources once the new checker exists.
- **Corpus code is data.** It is read and parsed, never compiled, executed, or put on a classpath.
- **The harness checks itself.** Every invariant has negative tests, and calibration runs over the whole corpus
  measure false failures and missed detections.

## Corpus

### Manifest

`conformance/corpus.txt` lists one entry per line in whitespace-separated columns; `#` starts a comment.

| Column | Meaning |
|---|---|
| id | Entry name, used in paths and reports. |
| tier | `core` or `extended`. |
| level | Java source level the entry is parsed at (javac `--release`). |
| indent | The entry's indentation unit: a number of spaces, or `tab`. |
| cont | The entry's continuation indentation, in indentation units: `0` (paragraph style), `1`, or `2`. |
| origin | `maven <group>:<artifact>:<version>`, or `local <dir> <dir> …` with directories relative to the repository root. |

For each Maven entry, Gradle resolves the `sources` classifier jar without transitive dependencies and unpacks its
`.java` files into `conformance/build/corpus/<id>/`. Local entries are read in place. The version in the manifest is
the pin, and dependency resolution and verification work as for any other dependency, without extra checksums.

The level is the bytecode level of the project's published binary jar, which is the project's source level. It is
determined once, from the class files, when an entry is added. A `module-info.java` is parsed at least at level 9.
None of the current sources jars contain `META-INF/versions` sources.

The indent and continuation columns record the project's own style, so that a checker or repair can be run against
the style the project uses as well as against the 2π Code Humanizer default. They were measured from the
leading whitespace of the unpacked sources. For each project, the most common increase after a line that opens a
block gave the unit, and the most common increase after a line that is wrapped gave the continuation.

### Entries

| id | Tier | Level | Indent | Cont | Origin | Style evidence |
|---|---|---|---|---|---|---|
| gson | core | 8 | 2 | 2 | `com.google.code.gson:gson:2.15.0` | 2-space indentation |
| commons-io | core | 8 | 4 | 2 | `commons-io:commons-io:2.22.0` | 4-space |
| netty-buffer | core | 8 | 4 | 2 | `io.netty:netty-buffer:4.2.21.Final` | 4-space |
| junit-jupiter-api | core | 17 | tab | 2 | `org.junit.jupiter:junit-jupiter-api:6.1.3` | tabs, records, text blocks |
| jetty-util | core | 17 | 4 | 1 | `org.eclipse.jetty:jetty-util:12.1.15` | Allman braces |
| javaparser-core | core | 8 | 4 | 2 | `com.github.javaparser:javaparser-core:3.28.2` | CRLF files, much non-ASCII text |
| humanizer-self | core | 25 | 4 | 0 | local, see below | this repository |
| java-features | core | 25 | 4 | 0 | local `conformance/src/corpus/features` | targeted fixtures |
| guava | extended | 8 | 2 | 2 | `com.google.guava:guava:33.8.0-jre` | 2-space, heavy static imports |
| commons-lang3 | extended | 8 | 4 | 1 | `org.apache.commons:commons-lang3:3.22.0` | 4-space; wrapped lines split between 1 and 2 units |
| spring-core | extended | 17 | tab | 2 | `org.springframework:spring-core:7.0.10` | mostly tabs |
| hibernate-core | extended | 17 | tab | 2 | `org.hibernate.orm:hibernate-core:7.4.16.Final` | tabs, records, pattern matching, `///` comments; 6,238 files |
| eclipse-collections | extended | 17 | 4 | 2 | `org.eclipse.collections:eclipse-collections:13.0.0` | Allman |
| jackson-core | extended | 8 | 4 | 1 | `com.fasterxml.jackson.core:jackson-core:2.23.0` | partly Allman |
| antlr4-runtime | extended | 8 | tab | 1 | `org.antlr:antlr4-runtime:4.13.2` | tabs |

**humanizer-self** lists every `src/main/java` and `src/test/java` directory in the repository and is parsed at level 25.
A harness test fails when a source directory exists that the entry does not list. Deliberately invalid fixtures live
outside those directories (`src/test/fixtures`, `src/corpus`) and are therefore excluded. Its target is zero
findings. That target is reported; making any finding in humanizer-self fail the run is a later switch.

**java-features** holds small in-repo files covering what the downloaded projects may not:
- final language features from Java 9 through 25: modules, `var`, switch expressions, text blocks, records, pattern
  matching for `instanceof` and `switch`, record patterns, sealed types, unnamed variables, module imports, flexible
  constructor bodies, compact source files and instance `main`;
- `///` Markdown doc comments;
- Unicode escapes, including ones that spell comment markers;
- non-ASCII identifiers and text;
- CRLF, mixed line endings, a missing final newline, and a UTF-8 byte order mark;
- one file for each construct that parsers are known to misprint, fail to parse, or keep as whitespace: type
  annotations on varargs and in array
  creation, receiver parameters, Javadoc tabs, double-hash references, and return tags, block statements in a switch
  expression's colon case, a lambda in a superclass constructor call, explicit constructor type arguments, a stray
  semicolon between top-level classes, and a Control-Z at the end of the file;
- rare but valid syntax, kept so that it stays handled: type annotations, C-style array
  declarators, intersection casts, method references, empty statements and labels, comments between any two tokens,
  and Javadoc forms.

The fixture directory is marked `-text` in `.gitattributes` so checkout preserves its bytes.

## Pipeline

### Module

A new Gradle project `:conformance` with package `com.twopiexpressions.humanizer.java.conformance`. Both its main and test source
sets compile at `--release 25`, because it parses Java 25 with javac and always runs on the JDK 25 toolchain. It uses
only the public `com.sun.source` and `javax.tools` APIs of `jdk.compiler`, with no `--add-exports`. It is not
published.

A check confirmed that a javac 25 parse-only task provides what the invariants need, at `--release 8`
as well as at 25:
- the doc comment of each declaration, both `/** */` and `///`;
- the start and end source positions of each literal;
- the computed value of each text block.

Syntax beyond the requested level is reported as an error diagnostic.

### Contracts

```java
interface Transformer {
    String id();
    TransformResult transform(SourceUnit unit);
    default Optional<String> pairedChecker() { return Optional.empty(); }
}
record TransformResult(Status status, byte[] output, Set<String> repairedRules, Optional<String> expectedFailure) {}
    // Status: UNCHANGED, CHANGED, UNSUPPORTED. expectedFailure is set only by the mutation test transform.
interface Checker { String id(); CheckResult check(SourceUnit unit); }
record CheckResult(Status status, List<Finding> findings, String problem) {}   // Status: CHECKED, UNPARSABLE, FAILED
record Finding(String rule, int line, int column, String message, boolean repairable) {}
record SourceUnit(String entryId, String rootName, Path root, Path relativePath, byte[] bytes, int sourceLevel, Style style) {}
record Style(IndentUnit indent, int continuationLevels) {}
```

These are harness contracts; the engine adapts its own contracts to them. The tree-based invariant I6 needs no flag
for changed tokens.

`pairedChecker` names the checker that belongs to the same implementation as a repair transform. Only that
checker's findings in the transform's output can raise `REPAIR_INCOMPLETE`.

A `SourceUnit`'s bytes are also on disk at `root.resolve(relativePath)`. `rootName` distinguishes the source directories of a local entry. Output goes to
`<run>/<entry>/<rootName>/<relativePath>`.

### Style configuration

Each unit carries the style of its corpus entry. A checker or repair reads it from the unit, and so each corpus
project can be checked against its own style as well as against the 2π Code Humanizer default (four spaces, paragraph
style). The [formatting contract](../formatting-contract.md) defines the options. The engine's other options keep
their defaults, and its automatic maximum line length is chosen once per source root of an entry, from all of that
root's files.

### Per-file steps

Files are processed sequentially in sorted path order, so reports are deterministic.

1. Read the bytes.
2. Parse the input with javac at the unit's level, in parse-only mode with no annotation processing.
3. Run every checker on the input.
4. Run the transform, then run it again on its own output for the idempotence check.
5. Write any changed output to `conformance/build/conformance/<run>/<entry>/<path>`.
6. Evaluate the invariants.
7. Run every checker on the output, if it changed.
8. Record the file.

When javac cannot parse the input, the file is recorded as `INPUT_UNPARSABLE`. Then only I2 (the input must stay
unchanged) and I8 apply.

### Included transforms

- Transform `identity`.
- Calibration transforms (see "Harness verification"): `retab`, `move-eol-comments`, `block-eol-comments`,
  `insert-braces`, and `mutate`.

The entry point is `ConformanceMain`; its options are in the [harness guide](../harness-guide.md). It exits with 1
when any run has a hard failure and 0 otherwise.

## Invariants

Every invariant applies to every transform. For an input that javac cannot parse, only I2 and I8 apply. A violation
is a hard failure, except in `mutate` runs (see "Harness verification").

| | Invariant |
|---|---|
| I1 | An `UNCHANGED` result returns the input bytes exactly. A `CHANGED` result must differ from the input. |
| I2 | If the input parses, the output parses at the same level. If it does not, the output equals the input. |
| I3 | The transform is idempotent: transforming the output yields the output again, byte for byte. |
| I4 | The output is valid UTF-8, and it has a byte order mark exactly when the input has one. |
| I5 | Line endings: a uniform file keeps its line-ending style; a mixed file gains no line-ending style it lacked; a final line ending is neither added nor removed. The engine's `final-newline` setting may add or remove one when it is `forced` or `prohibited`; the harness runs with the default, `allowed`. |
| I6 | Same program: input and output have the same canonical tree. |
| I7 | Comments survive, even when moved and reformatted. |
| I8 | The transform does not throw. `UNSUPPORTED` is an allowed result, and the output must then equal the input. |
| I9 | Confinement: the output differs from the input only in the lines the transform reports changing. For the engine, those are the input lines that its passes' edits touch, mapped back through every pass; text inserted at the start of a line that a later pass joins to the line before marks both lines. |

### I6 Same program

The canonical tree is a depth-first serialization built by a `TreeScanner` over the javac parse tree.
- Each node contributes its kind.
- Names, operators, and modifiers contribute their exact text.
- Literals contribute their exact source spelling, taken from the source positions. `0x10` therefore differs from `16`,
  and `'\t'` from a literal tab character.
- Text blocks contribute their computed value instead, so a text block may be re-indented as a whole.
- Where a statement body is a single statement that is not a block, the canonical tree records it as a block holding
  that statement. Statement bodies are those of `if`, `else`, `for`, enhanced `for`, `while`, and `do`. With this
  rule, inserting braces is not a change, while moving an `else` to a different `if` is.
- Parentheses around an expression are not recorded: the tree's own shape records the grouping. With this rule,
  repair's parentheses around a whole return or assigned expression, or around an operand of an operator of lower
  precedence, are not a change, while a regrouping such as `(a + b) * c` for `a + b * c` is.
- Differences that cannot change the program are not recorded, so that the engine's repairs of them pass:
  - the case of a long literal's `L` suffix;
  - an empty statement among the statements of a block or a `case`, or among the declarations of a file;
  - the order of the imports, which are recorded as a sorted set;
  - the order of a type's methods and constructors, recorded as a sorted set after the type's other members, whose
    order does matter.

Comments and whitespace are not part of the tree.

### I7 Comments

Comment text is normalized: comment markers (`//`, `///`, `/*`, `/**`, `*/`, and leading `*` on each line) are
removed and all whitespace is collapsed. The normalized text is then split into words. Two checks apply.

- **Doc comments stay with their declaration.** For each declaration, the doc comment that javac's `DocTrees` reports
  (a `/** */` or `///` comment) must be the same before and after, after normalization. A declaration is identified
  by its enclosing type path, kind, name, parameter types as spelled, and its position among declarations that share
  all of these. Moving a doc comment to a different declaration fails.
- **All comment words, in order.** The words of all comments in the file, in file order, form one sequence, and
  input and output must have equal sequences.
  - Equal sequences pass. That covers end-of-line comments turned into inline block comments, comments moved above
    their line, several trailing comments moved together, and comments re-wrapped or re-indented.
  - When the same words appear in a different order, I7 does not fail. The harness reports a `COMMENT_REORDERED`
    discrepancy. This happens when a comment moves past another comment.
  - A lost, added, or changed word fails I7.

Comments are found by a harness lexer that does not depend on javac or on any formatter backend. It follows the Java
lexical grammar: Unicode escapes are translated first, and string, character, and text block literals are skipped.

Two cross-checks against javac guard the lexer on every run:
- each doc comment that javac reports must coincide with a lexer comment;
- no lexer comment may overlap the source range of a literal or identifier node in the javac tree.

A cross-check mismatch is a `LEXER_DISAGREES` hard failure. It means the harness is wrong, and then I7 cannot be
trusted for that file.

**Known limits.**
- I7 is a lexical check. It cannot tell a comment that moved to a misleading place from one that moved correctly,
  and it does not check how a non-doc comment relates to nearby code.
- I7 ignores whitespace inside comments, including in `<pre>` blocks and code samples. A repair that collapses such
  whitespace passes I7 unnoticed.
- How often I7 fails falsely on real repairs is measured by calibration (below), and it is tuned when the first real
  repair rules land.

## Repair completeness

- **`REPAIR_INCOMPLETE` is a hard failure.** It is raised when the checker finds a repairable violation in output that
  the transform produced. The implementation then contradicts itself, so either the repair or the checker is wrong.
- **Findings present in the input but gone from the output are reported as repaired.**
- **Comparing with another checker.** The harness can also match another checker's findings against the engine's, by
  rule and line, with a rule map and a ledger of verdicts. A run includes it only when it names a reference checker,
  and it is not part of evaluation.

## Stress runs

Real code asks little of a repair: most files are already close to a style. Stress runs ask much more, so that defects
such as repair cycles, where one rule undoes another, show up. A stress run fails *expectedly* when:
- every repair settles, with no cycle, no pass that does not settle, and no invalid result;
- a second repair changes nothing;
- nothing the checker calls repairable is left;
- every finding left is one the checker reports as not repairable, with its reason.

Anything else is a defect.

**Tiny line limits.** The repair runs with maximum line lengths of 40, 20, and 4 columns, so that every candidate break
of guideline 5 is taken. Many lines cannot fit, and each must be reported as such.

**Flattened inputs.** Every line break that is not needed is removed first: a line break remains only where it ends a
line comment. Whitespace and comments stay; text blocks and comments, which are tokens, are unchanged. The repair then
rebuilds the whole layout. The result need not equal any other formatting of the file. It must only meet the
conditions above, with each rule's findings on the result either absent or admitted as not repairable. Guava's
generated `PublicSuffixPatterns` already has this form.

**Findings a repair creates.** On the corpus as it is, a repair that leaves a file with more findings of a rule that are
not repairable than the input had has created a problem it cannot finish. The run reports each such file.

## Harness verification

### Unit tests (part of `./gradlew build`)

- Each invariant checker runs on input and output pairs written inline in the tests, so that line endings and byte
  order marks are explicit. For each invariant there is at least one passing pair and one failing pair. The failing
  pairs include:
  - a renamed identifier, a changed operator, and a respelled literal;
  - an `else` moved to another `if`, and a re-indented text block whose value changed;
  - a lost comment word, and a doc comment moved to a different declaration;
  - a changed line ending, a removed byte order mark, and a removed final newline;
  - output that does not parse.
- The passing pairs include:
  - inserted braces;
  - an end-of-line comment turned into a block comment, a comment moved above its line, several comments moved
    together, and a comment re-wrapped onto several lines;
  - a text block re-indented together with its closing delimiter.
- Tests for the comment lexer cover:
  - comment markers inside string, character, and text block literals;
  - comment markers spelled with Unicode escapes, and `\u000a` inside a `//` comment;
  - `/*` inside a block comment, `/**/`, and `///` comments;
  - CRLF line endings and a byte order mark.
- Tests for parsing the manifest, and for comparing checkers, using hand-written test checkers, not a mocking
  framework.
- The humanizer-self coverage test.
- An end-to-end `ConformanceMain` run with the `identity` transform over the `java-features` entry.

### Calibration transforms

These transforms are known to preserve meaning and comments. The calibration runs apply each of them to the whole
corpus and must produce zero hard failures. Reordered-comment discrepancies are allowed and counted. Each transform
is idempotent and leaves the contents of text blocks alone.

| Transform | Change | Exercises |
|---|---|---|
| `retab` | Rewrites each line's leading whitespace to the same visual column using tabs where possible (tab stops of 4). | I5, I6 ignoring layout, I7 across re-indented block comments |
| `move-eol-comments` | Moves each end-of-line `//` comment onto its own line above its code line, with that line's indentation and line ending. Lines that start inside a comment or literal are skipped. | I7 moved comments, I5 inserted lines |
| `block-eol-comments` | Rewrites each end-of-line `//` comment (not `///`) as `/* … */` unless its text contains `*/`. | I7 marker changes |
| `insert-braces` | Wraps each single-statement body in braces at the source positions javac reports, except an `if` that directly follows `else`. | I6 brace normalization |
| `mutate` | Applies one deliberate change to each file and names the invariant it must break in `expectedFailure`. The change is chosen deterministically from those that apply to the file: rename an identifier (I6), swap a binary operator (I6), respell a decimal integer literal in hexadecimal (I6), drop a comment word (I7), move a doc comment to a declaration without one (I7), change one line ending in a uniform file (I5), or delete the `;` that ends a statement (I2). | Detection of real breakage |

In a `mutate` run, invariant failures are expected and do not fail the run. The run fails only with
`MUTATION_UNDETECTED`, raised for a file whose expected invariant did not fail. When a mutation also breaks another
invariant, for example I3 for a rename, that is expected too.

When a calibration run fails falsely, the harness is fixed. A false failure that cannot be fixed mechanically is
recorded as a known limit of the invariant, with the maintainer's agreement.

## Reports

Each run writes `conformance/build/reports/conformance/<tier>-<transform>/`.

**`summary.md`** has, in this order:
- the hard failures, each in full;
- a per-entry table with:
  - the number of files, the number javac could not parse, and the number changed;
  - hard failures by kind;
- the findings by rule, before and after repair.

**`results.jsonl`** has one JSON record per file: entry, path, statuses, invariant results, findings per checker on
input and output, and discrepancies with their verdicts. It exists so runs can be compared and analyzed with scripts,
and it is written without a JSON library.

## Hard failures and signals

| Hard failure (run fails) | Reported | Information |
|---|---|---|
| I1 to I8 | `COMMENT_REORDERED` | inputs javac cannot parse |
| `REPAIR_INCOMPLETE` | findings a repair creates | findings repaired |
| `LEXER_DISAGREES` | | |
| `MUTATION_UNDETECTED` (in `mutate` runs only) | | |
| a repair cycle, a repair that does not settle, an invalid repair | | |

## Out of scope

- Formatter behavior, which the rule engine provides.
- Compiling corpus projects, and checking semantics beyond the parse tree.
- Running in parallel, and comparing a run with an earlier one.
- Corpus projects beyond the ones listed.

## Risks

- **I7 may fail falsely on legitimate comment moves.** Calibration measures this before real repairs depend on it.
- **A corpus entry may not parse at its manifest level.** For example, a project may compile with a newer `-source`
  than its bytecode level. Such files are reported as unparsable, and when they are many the entry's level is
  corrected.
- **The extended runs may be slow.** For example, hibernate-core alone has thousands of files, each parsed by javac several
  times. If they are too slow for routine use, they stay manual, and the core tier remains the routine gate.
