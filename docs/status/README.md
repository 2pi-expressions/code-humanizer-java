# Implementation and design

Explore the formatter, its source model, and the tests that verify repairs.

- [Implementation overview](current-state.md) explains the source model, rule engine and front ends.
- [Java style survey](style-survey.md): what other Java style guides and tools require, compared with the 2π Code
  Humanizer.

## Designs

| Design | What it covers |
|---|---|
| [Evaluation harness](../specs/evaluation-harness.md) | Fixture comparison and stress runs. |
| [Technology choice](../specs/technology-choice.md) | Why the formatter uses javac with a lossless gap layer. |
| [Java source model](../specs/source-model.md) | Source positions, lossless edits, and repair invariants. |
| [Rule engine](../specs/rule-engine.md) | Regions left unformatted by `@formatter:off` and an explanation for every finding. |
| [Whitespace rules](../specs/whitespace-rules.md) | Configurable spaces and `line-comment-space`. |
| [Block layout](../specs/block-layout.md) | Blank lines, member separation, and markers that close together. |
| [Continuations](../specs/continuations.md) | Operators that begin lines, and return and assignment parentheses. |
| [List rules](../specs/list-rules.md) | Key-value lists, numeric alignment, and trailing commas. |
| [Long lines](../specs/long-lines.md) | Comments that move, exempt lines, introduced parentheses, and breaks before operators. |
| [Declarations and files](../specs/declarations-and-files.md) | Type, member, and file layout rules. |
| [Code statistics](../specs/code-statistics.md) | Measurements extracted from parsed Java source. |
| [Front ends](../specs/front-ends.md) | The `2pih4j` command, the Gradle plugin, and the samples. |
| [Comments and Javadoc](../specs/comments-and-javadoc.md) | `javadoc-shape`, `javadoc-tags`, `javadoc-form`, and the layout of block tags implemented; the formatter of documentation text is not built yet. |
