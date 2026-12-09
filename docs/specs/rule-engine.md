# Rule engine design

The engine that runs the rules. The rules come in groups, E1 to E8, and the front ends are F.

## Goal

Run the layout rules of the [formatting contract](../formatting-contract.md) over the gap layer's model. Checking and
repair use the same rules:
- **Checking** reports each violation with its range and an explanation.
- **Repair** applies the edits that the repairable violations carry, reads the result again, and repeats until no rule
  has anything left to repair.

## Placement

The `engine` Gradle project holds the formatter rules and repair engine.
- **Main.** Package `com.twopiexpressions.humanizer.java.engine`, release 17. It depends only on `:syntax`.
- **Harness.** Package `com.twopiexpressions.humanizer.java.engine.harness`, release 25. It holds the conformance components.
- **Tests.** Release 25.
- **Corpus.** The `engine` source sets join the `humanizer-self` entry.

## Configuration

`Configuration` holds the options of the contract's configuration section. It is immutable; a builder and `with`
methods give changed copies.

| Option | Type | Default |
|---|---|---|
| `indent` | `Indent`: a number of spaces or one tab | four spaces |
| `continuationUnits` | 0, 1, or 2 | 0 |
| `maxLineLength` | a positive number, or `AUTOMATIC` | `AUTOMATIC` |
| `bodyBraceOwnLine` | `ALLOWED` or `AVOIDED` | `AVOIDED` |
| `initializerBraceOwnLine` | `ALLOWED` or `AVOIDED` | `AVOIDED` |
| `unfittable` | `UNCHANGED`, `IMPROVE`, or `EXTREME` | `UNCHANGED` |
| `numericAlignment` | boolean | true |
| `keyValueAlignment` | `REQUIRED` or `PREFERRED` | `REQUIRED` |
| `returnParentheses` | boolean | true |
| `assignmentParentheses` | boolean | true |
| `trailingCommas` | `REQUIRED`, `FORBIDDEN`, or `ANY` | `REQUIRED` |
| `tabWidth` | the columns a tab advances to, for measuring lines | 4 |
| `blankLines` | `INDENTED` or `EMPTY` | `INDENTED` |
| `spaces` | `Spaces`: a `REQUIRED`, `FORBIDDEN`, or `ANY` for each configurable place of the whitespace rules | see the [whitespace design](whitespace-rules.md#configurable-spaces) |
| `splitDeclarations` | boolean | false |
| `emptyMethodBodies`, `emptyConstructorBodies` | `ALLOWED` or `COMMENTED` | `ALLOWED` |
| `finalNewline` | `FORCED`, `ALLOWED`, or `PROHIBITED` | `ALLOWED` |
| `mixedArrayDeclarations` | boolean | false |
| `maxBlankLines` | a number, at least 1 | 1 |
| `reorderOverloads` | boolean | false |
| `javadocForm` | `KEPT`, `BLOCK`, or `MARKDOWN` | `KEPT` |

**The automatic maximum line length.** It is chosen from the [code statistics](code-statistics.md)
of all the source files, not of each file alone, so that every file of a code base gets the same limit. The engine
works one file at a time, so a caller resolves the limit first, with `CodeStatistics.automaticLimit()` and
`Configuration.resolved(int)`. The engine refuses a configuration whose limit is still `AUTOMATIC`.

**Brace placement.** `AVOIDED` is not "forbidden": a brace that begins a list element, a statement, or a member keeps
its line, and so does one with a comment before it. Bodies and array initializers have separate settings, because a
code base may avoid the one and not the other.

## Layout

`Layout` is a read-only view of a model under a configuration. It is built once per pass. It holds the following.

**Lines.** For each line:
- its number, start, content end, and terminator;
- its indentation: the spaces and tabs before the first character that is not one;
- its first and last significant tokens, or none for a blank or comment-only line;
- whether it starts inside a multi-line token, such as a text block or a block comment. Such a line's indentation
  belongs to the token, so rules never judge it.

**Widths.**
- The width of an indentation is measured in columns. A tab advances to the next multiple of the unit's width, which is
  the number of spaces, or `tabWidth` for a tab unit.
- A line's length is measured in the same columns, through its last character before the terminator.

**Blocks.** Every pair of `()`, `[]`, `{}`, or `<>` whose tokens have the roles `OPEN` and `CLOSE`, matched by nesting.
Comparison operators have the role `OPERATOR`, so they are never brackets. A block knows its open and close tokens and
their lines. It is multi-line when they are on different lines.

## Rules

A rule has an identifier and checks a layout:

```java
public interface Rule {
    String id();
    List<Violation> check(Layout layout);
}
```

A `Violation` has two parts:
- a `Finding`: the rule, a start and end offset, a 1-based line and column, a message, and whether it is repairable;
- the `Edit`s that repair it, which are empty when it is not repairable.

**Checking has no side effects.** Computing a repair's edits is part of checking, because a repair is known only for
a diagnosed violation. That way repair changes only diagnosed regions.

## The engine

`Engine` runs an ordered list of rules.
- **`check`** returns the findings of all rules, sorted by offset and then by rule.
- **Regions left unformatted.** From the line of a comment that holds `@formatter:off` to the line of the next comment
  that holds `@formatter:on`, or to the end of the file, no finding is reported and no edit applied. A finding outside
  such a region whose repair would change it is reported as not repairable, since repair never applies it.
- **`repair`** runs passes:
  1. A pass takes the first rule, in order, that has a repairable violation.
  2. It applies that rule's edits that do not overlap. When two overlap, the first is kept and the other is left for
     a later pass.
  3. It reads the result into a new model.
  4. The next pass starts again at the first rule.

  Repair ends when no rule has a repairable violation.
- **Failures.**
  - Every text that a pass produces is remembered. A pass that returns to an earlier text is a cycle, and passes
    beyond a bound diverge. The input is recorded as pass zero, so a return to the original text closes a cycle.
    Both failures are reported as `RepairException`. The file writer applies a repair only after the engine
    returns successfully. For a failed repair it leaves the working file untouched and supplies the original
    bytes when an output copy is requested.
  - A pass whose result the gap layer declines is reported the same way, because a repair must not make the file
    invalid.
- **Result.** A `RepairResult` has the final model, the passes made, and the findings that remain.

**Explanations.** A finding says what is wrong at its place. `Explanations` records, for every rule, why the rule
exists and what to do about a finding, in words that apply without the tool. `Finding.describe()` writes a finding
with both, for a person or an agent:

```text
12:5: long-suffix: A long literal ends with 'L' (repair fixes this)
    Why: A lower-case 'l' looks like the digit '1'.
    Fix: Write the suffix of a long literal as 'L'.
```

Agents write much of the code a checker reads; a finding that explains its rule teaches it, so the next code follows
it. A test requires an explanation for every rule of the standard set.

The rules run in the order of their groups.

## Harness components

- **Checker `humanizer`.** It reports the findings of all rules, each under its rule's identifier.
- **Transform `humanizer-repair`.** It repairs with all rules, reports the regions of the lines changed, and declares
  `humanizer` as its paired checker.
- **Configuration from the corpus entry.** The entry's style gives the indentation unit and the continuation
  indentation. The other options keep their defaults, and the automatic maximum line length is resolved once per source
  root of the entry, from all of that root's files.
- **Stress runs.** `StressMain` runs the repair with tiny line limits and on flattened inputs; see the
  [evaluation harness design](evaluation-harness.md#stress-runs).
- **Run tasks.** They are listed in the [harness guide](../harness-guide.md).

## Tests

- **Layout:** lines, indentation widths with tabs, multi-line tokens, and block matching.
- **Engine:** with rules written for the tests, check sorts and merges, repair settles, overlapping edits wait for a
  later pass, and a cycle, a divergence, and a declined result are each reported.
- **Harness components:** the checker and the transform are found by name.
