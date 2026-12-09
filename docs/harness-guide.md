# Harness guide

How to build, test, and run the evaluation harness. What the harness checks, and why, is in the
[evaluation harness design](specs/evaluation-harness.md).

## Build and tests

`./gradlew build` compiles every project and runs the unit, fixture, and verification tests. Gradle 9.9.1 runs on
any JVM 17 or newer. Compilation uses a JDK 25 toolchain. The corpus runs below are opt-in.

## Coverage

The standard report uses the same assertion-enabled tests to show raw JaCoCo counters and progress toward zero
missed branch outcomes. The target excludes identifiable branches into assertion failures or proven unreachable
defensive paths. Ordinary paths through the same conditions still count. An observed assertion throw fails
the report task. An unexpected defensive execution appears as **Unexpected** and its outcomes stay in scope
pending investigation.

`./gradlew check` measures **assertion-backed coverage** and verifies the [gap ledger](coverage-gaps.md). Its
union includes unit and component tests with specific expectations, checked Java examples, and end-to-end CLI and
Gradle consumer tests. The Gradle fixture records the build daemon and isolated worker. Run
`./gradlew renderMeasuredCoverage` to see measured gaps or `./gradlew verifyCoverageGapClassification` to verify
their dispositions. Outputs are under `build/reports/jacoco/jacocoUnionReport/`.
`missed-branch-lines.md` lists source lines with missed outcomes, gives their counts by production area,
and checks that the line counts add up to the measured package totals. For a line with several conditions,
inspect the callers or isolate the rule to identify the missing outcome. A reachability proof covers that
specific outcome within its stated scope. [Branch reachability](branch-reachability.md)

Run the following for **partial-detection coverage**. Each property selects its own suites.

```sh
./gradlew renderMeasuredCoverage -Phumanizer.corpusCoverage=true \
  -Phumanizer.smallCorpusCoverage=true -Phumanizer.extendedCorpusCoverage=true
```

Core includes parser fixture smoke checks, corpus identity, calibration, syntax, repair, flattened-input stress,
and 40-, 20-, and 4-column stress. Small includes original and transformed sources in prepared and compacted form,
alternate layout and Javadoc settings, and curated Java samples stressed with either all rules or only line-length
repair. Extended includes ordinary repair over the whole tier and a 44-column expanded-Javadoc pass over a named
subset. The [gap report](coverage-gaps.md#corpus-sources) lists the sources and checks.
The report measures execution under those checks. Outputs are under `build/reports/jacoco/partialDetectionCoverage/`.
The harness reports failures and discrepancies from individual runs.

Both reports count each exercised production location once within their own suite selection. Read their counts
independently because the sets can overlap. The annotation declarations have no executable code. CLI and Gradle
code may have few detector hits because the corpus harness invokes the source model and repair engine directly.

For separate JVM recordings, use `-Phumanizer.additionalCoverage=<path-list>` for assertion-backed suites or
`-Phumanizer.detectionCoverage=<path-list>` for detectors. Use operating-system path separators and pass
`'-PcoverageImportedSuites=kind=suite;kind=suite'` with one label per file in order. Run the two selections in
separate invocations. Use recordings from the exact production class files and retain the build, runtime, suite,
and invocation beside each recording. Reject a report if JaCoCo reports a class-ID mismatch.

## Corpus

| Task | Runs |
|---|---|
| `:conformance:corpusCore`, `:conformance:corpusSmall`, `:conformance:corpusExtended` | Resolve and prepare the corpus entries of a tier under `conformance/build/corpus`. The run tasks depend on them. |

### Test local projects

Create `local-java-projects.txt` in the Humanizer checkout. It is ignored by Git. List one project root per line,
using an absolute path, a path relative to the checkout, or a path beginning with `~/`. Blank lines and lines
starting with `#` are allowed. List projects known to compile. Their Java source can be nested and their build
system can differ from Humanizer's.

```sh
./gradlew :engine:engineLocalCorpus
./gradlew renderMeasuredCoverage -Phumanizer.localCorpusCoverage=true
```

The harness reads Java files without running the projects' builds. It parses each UTF-8 source with the harness
JDK, applies repairs in memory, and checks program preservation and idempotence. Inputs javac cannot parse are
counted as skipped. Layout findings alone are permitted. A refusal on parsed input or a failed invariant fails
the local run. The aggregate report gives project, file, physical-line, skip, repair and failure counts without
identifying the projects or files.

The second command includes this run in additional partial-detection coverage. The normal assertion-backed
coverage and `check` use retained inputs and are repeatable without the local list.

### Small corpus sources

The Small tier uses pinned Maven artifacts and runs the source transformation tools locally. It keeps source inputs and
generated copies in the build directory. `:engine:engineSmall` checks the prepared Java input against the formatter's
output. `:engine:engineFlattenedSmall` compacts line breaks before repair and checks for declines, failed repairs,
and unstable output. Known changes by an input generator precede the formatter checks.

The [coverage gap report](coverage-gaps.md#corpus-sources) lists the measured projects, versions, licenses, and source profiles.

- Java Comment Preprocessor 7.3.0 strips comments from a copy of nanojson. [JCP](https://github.com/raydac/java-comment-preprocessor#how-to-remove-all-comments-from-sources)
- ProGuard 7.8.2 renames classes and members in the minimal-json binary. CFR 0.152 decompiles the result to Java.
  The corpus consumes those Java files and never executes the transformed library.
  [ProGuard](https://github.com/Guardsquare/proguard/releases/tag/v7.8.2) · [CFR](https://central.sonatype.com/artifact/org.benf/cfr/0.152)

### Extended corpus sources

Extended covers larger Java libraries and individually selected OpenJDK 25 sources. It includes all Java files
in the pinned Hibernate ORM and Guava source archives. OpenJDK sources are fetched from the exact 25 GA commit,
verified against `conformance/openjdk-25.txt`, and kept beside their upstream license notices under `build/corpus`.
The allowlist admits only BSD-3-Clause JLine and Apache-2.0 Xerces files with explicit notices. General OpenJDK
code carries GPLv2 with the Classpath Exception where designated. [OpenJDK license](https://github.com/openjdk/jdk/blob/6c48f4ed707bf0b15f9b6098de30db8aae6fa40f/LICENSE)
· [File and digest manifest](../conformance/openjdk-25.txt)

The first `:conformance:corpusExtended` run resolves the Maven source archives and downloads the pinned OpenJDK
files. Later runs can use `--offline` with the archives and verified files already present.

## Runs

Each task runs over one tier and fails when its run has a hard failure.

| Task | Runs |
|---|---|
| `:conformance:conformanceCore` | The `identity` transform, without checkers. |
| `:conformance:calibrateCore` | Each calibration transform in turn, with no checkers. |
| `:syntax:syntaxCore` | The source model's round trip, `gap-roundtrip`, and its braces repair, `gap-braces`, with the checker `multiline-body-braces`. |
| `:engine:engineCore` | The engine's repair, `humanizer-repair`, with its checker `humanizer`. |
| `:engine:engineStressCore` | The engine's stress run with line limits of 40, 20, and 4 columns. |
| `:engine:engineFlattenedCore` | The engine's stress run on flattened inputs. |
| `:engine:engineCreatedCore` | The engine's repair of the corpus as it is, reporting each file whose repair leaves more findings of a rule that are not repairable than the input had. |

Replace `Core` with `Small` or `Extended` to select another tier. These tasks cover additional configurations.

| Task | Settings |
|---|---|
| `:engine:engineLayoutSmall` | Zero continuation indent, alternate brace and array layout, preferred key-value alignment, and no trailing commas. [Layout settings](../engine/src/harness/settings/layout.properties) |
| `:engine:engineDocumentationSmall` | Block Javadoc with expanded tags, comments in empty bodies, and preservation of lines that cannot fit. [Documentation settings](../engine/src/harness/settings/documentation.properties) |
| `:engine:engineDirectedFixtures` | Check curated example inputs at 38 and 72 columns with all rules and the alternate layout settings. [Input selection](../conformance/directed-fixtures.txt) |
| `:engine:engineIsolatedFixtureWidths` | Check the same inputs and widths with line-length repair enabled alone. |
| `:engine:engineNarrowExtended` | Check both OpenJDK subsets, Guava, Caffeine, Protocol Buffers, HttpClient, and Commons Compress at 44 columns with the documentation settings. |

## Samples

`./gradlew :cli:test`, part of `build`, repairs the edge-case samples under `samples/input` into
`cli/build/samples` and compares the results with `samples/expected`. `./gradlew :cli:updateSamples` rewrites
`samples/expected` after an intended change; see the [samples](../samples/README.md).

`:syntax:syntaxClasspath` and `:engine:engineClasspath` print a harness class path, for runs outside Gradle, such as
time and memory measurements.

### Test one rule

Run `:engine:testRuleClosingMarkerLine` to check one rule's expected Java and diagnostics. Run
`:engine:verifyRuleClosingMarkerLine` to require 100% branch coverage for that rule from the same tests.
`:engine:verifyIsolatedRuleBranches` verifies every rule in the isolated suite and runs during `check`.

Each test task runs one method of `IsolatedRuleTest` in its own JVM with a fresh JaCoCo recording.
The test selects the named production rule through the normal rule catalogue and applies it as the only rule to
real parsed Java. Its assertions cover the repaired source, remaining diagnostics, and a stable second pass.
An independent report checks every branch in the rule's entry point and implementation helpers listed in
`engine/isolated-rules.txt`. Shared collaborators such as the parser and the engine retain their own coverage.
One helper can be listed for multiple rules when each must exercise it independently.

To qualify another rule, add a row with its ID and the complete method scope, then add the matching camel-case
test method. List added rule implementation helpers whenever the rule changes. Use ordinary parsed Java,
including alternate settings or a case that earlier rules normally rewrite. If the source model proves a branch
impossible, document the invariant and simplify the code only when that proof preserves behavior. Every branch
still present in a qualified scope must execute. The coverage verifier rejects missing recordings, missing
methods, and missed branches.
An isolated test can reuse the same input and expected Java files as the CLI tests. Put the files under
`samples/input/isolated-<rule-id>` and `samples/expected/isolated-<rule-id>` and use `expectSample`.

The source model provides some useful invariants for this work. Braces are paired and blocks are returned in
opening-token order. The opening-marker rule can take the last block opener on each line, and the empty-block
rule can look up the brace paired with a closing brace even when the source starts with `static`. Literal tokens
already carry their raw spelling. The lexer gives comments that start with three slashes a separate token kind.
These invariants let the rules use the parsed source directly.

The per-rule XML and the summary are written to `engine/build/reports/jacoco/isolated-rules/`. The standard
assertion-backed union includes these recordings. Corpus recordings stay in the partial-detection union.

### Testing rule order

Trace the normal repairs before classifying an uncovered branch as unreachable. If an earlier rule changes the
input that reaches a later rule, add a Java input and an expected file using the existing `rules` selection.
Assert the remaining diagnostic when the isolated rule has to leave input alone. Where the order itself matters
to the test, pass selected production rules in the desired order to `Engine` in a component test. Check the pass
sequence, repaired bytes, remaining findings, and a stable second repair. Compare alternate orders for independent
rules and keep any specified precedence in the standard pipeline.
[RuleOrderTest](../engine/src/test/java/com/twopiexpressions/humanizer/java/engine/rules/RuleOrderTest.java) · [Java fixtures](../engine/src/test/fixtures/rule-order/)

## Options of `ConformanceMain`

| Option | Meaning |
|---|---|
| `--repo <dir>`, `--corpus <dir>`, `--out <dir>` | Locations: the repository, the unpacked corpus, and the output. |
| `--tier core\|small\|extended` | The tier to run. |
| `--transform <id>` | A transform; repeatable, one run each. Without it, `identity`. |
| `--checker <id>` | A checker to run on input and output; repeatable. One named `reference`, when present, is the one the others are compared with. |
| `--only <entry>` | Restricts the run to one corpus entry. |
| `--no-checkers` | Runs no checker; calibration uses it. |

## Options of `StressMain`

`--repo`, `--corpus`, `--out`, and `--tier` work as above. Repeat `--only` to select multiple entries.

| Option | Meaning |
|---|---|
| `--max <columns>` | A fixed line limit instead of the automatic one; repeatable, one run each. |
| `--flatten` | Removes every line break that does not end a line comment before repairing. |
| `--settings <file>` | Applies Java properties to each source root’s formatting configuration. An explicit `--max` selects the width for that pass. |
| `--manifest <file>` | Selects a different corpus manifest with the same columns. |
| `--rules <ids>` | Runs the listed production rule IDs in their supplied order for a detector pass. Separate IDs with commas. Omit the option to use the production rule order. |

## Reports

- **Conformance runs.** `<project>/build/reports/conformance/<tier>-<transform>/summary.md`, with
  `results.jsonl` beside it, one JSON record per file.
- **Stress runs.** `engine/build/reports/stress/<tier>-stress-<limit>[-flattened][-<manifest-name>][-<settings-name>][-<rule-ids>].md`.
