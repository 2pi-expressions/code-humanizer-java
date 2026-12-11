# 2π Code Humanizer for Java: documentation

Use the usage guide to run your first check, preview a repair, or add the Gradle plugin to a project.
If a result surprises you, use the formatting contract to understand the choice. If you plan to change a rule,
follow the contributing and harness guides before editing the engine.

- [Implementation overview](status/current-state.md) — the source model, rule engine, front ends and conformance checks.
- [Why a Java Code Humanizer](why.md) — what Java's whole-file formatters cost and how the tool is tested.
- [Install `2pih4j`](installation.md) — Linux packages, portable archives for Linux, macOS, and Windows, and the JDK launcher.
- [Using the 2π Code Humanizer](usage.md) — the Gradle plugin and the `2pih4j` command, in another project.
- [How Java Humanizer helps people read code](style.md) — the reasons for grouping, line breaks, and alignment.
- [Formatting contract](formatting-contract.md) — the rules for Java: the behavior the implementation preserves and
  enforces, and how it applies the repository's
  spirit of formatting.
- [Design decisions](decisions.md) — how Java is read, which Java versions, how an implementation is judged, and
  the front ends.
- [The Java guide](java-guide.md) — an essay on Java style that informs the formatting contract.
- [Import-policy annotations](annotations.md) — the independent annotation API and its recognition semantics.
- [Contributing](contributing.md) — local change and validation discipline.
- [Harness guide](harness-guide.md) — how to build, test, and run the evaluation harness, its stress runs, and the
  [samples](../samples/README.md).
- [Coverage gaps](coverage-gaps.md) — the measured production coverage and the work remaining to close its gaps.
- [Defensive and dead code review](coverage-guard-review.md) — the purpose of unexercised guards and their test boundaries.
- [Branch reachability](branch-reachability.md) — proofs for specific missed outcomes and their scope.
- [Java style survey](status/style-survey.md) — what other Java style guides and tools require, and what the 2π Code
  Humanizer covers.
- [Design specs](specs/README.md) — the accepted design of each part: the
  [technology choice](specs/technology-choice.md) explains how Java is read, apart from the designs of the checks
  and repairs.

The common Code Humanizer project holds what applies to every language. This
implementation's entries are its [README](../README.md) and [AGENTS.md](../AGENTS.md).
