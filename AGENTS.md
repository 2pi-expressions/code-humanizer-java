# 2π Code Humanizer for Java: agent instructions

The canonical [`humanizer-java`](skills/humanizer-java/SKILL.md) and
[`twopi-java-annotations`](skills/twopi-java-annotations/SKILL.md) skills are live-linked into supported provider
search roots. Do not regenerate provider-specific prose copies.


## Entry

Start with these documents.

1. [README.md](README.md)
2. [docs/README.md](docs/README.md), the documentation index
3. [docs/status/current-state.md](docs/status/current-state.md)
4. the [design decisions](docs/decisions.md), the [formatting contract](docs/formatting-contract.md), and the
   task's design under [docs/specs/](docs/specs/README.md)

## Working rules

- Use Gradle, not Maven, for this build, from this directory: `./gradlew build`. A Maven-compatible publication does
  not make Maven the build system.
- Implementation-local unit tests live in the normal Gradle `src/test` tree; the conformance harness and its corpus
  live in `conformance`.
- For a checking or repair defect, add or extend the checked input and expected-result samples under
  [samples/](samples/README.md) as well as a focused test.
- When changing parser behavior, characterize the existing behavior and test the affected syntax before the change.
- Every rule has an explanation in `Explanations`, which the reports and the generated agent skill show; a rule
  without one fails a test.
- Before committing a rule change, run the build and, for changes that can alter repairs, the harness's core and
  extended runs and the core stress runs; see the [harness guide](docs/harness-guide.md). Any hard failure, defect,
  or discrepancy blocks the change.

## Implementation boundary

The build uses Gradle 9.9.1 with a JDK 25 toolchain. Java source is read with javac's parser and the gap layer of
the `syntax` project, as the [technology choice](docs/specs/technology-choice.md) explains; do not add another parser
library as a dependency.

Packages begin with `com.twopiexpressions.humanizer.java`. The Maven group is `com.2pi-expressions.humanizer`. The `annotations` project is an independent public API,
used by other 2π projects: changes to its annotation names, retention, targets, or meaning are
compatibility-sensitive. No rule recognizes those annotations yet; that requires semantic type resolution.
