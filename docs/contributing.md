# Contributing

Build and test with the checked-in wrapper: `./gradlew build`. Gradle 9.9.1 runs on any JVM 17 or newer; compilation
uses a JDK 25 toolchain that Gradle finds locally or provisions through the foojay resolver.
The packaged-command tests use JDK 17, which Gradle likewise finds or provisions.
New code documents every declaration, whatever its visibility, with what it is for rather than what it does, and
follows the documentation rules it enforces: `2pih4j check --rules javadoc-shape,javadoc-tags` on the source
directories finds nothing. The `annotations` project compiles to Java 8 bytecode, so that any code base can use it.

The evaluation harness, its corpus runs, and its stress runs run outside `build`; see the
[harness guide](harness-guide.md). A run fails only on a hard failure.

## Format this project's Java

Run the formatter built from this checkout in explicit format mode when updating the project's whole Java source
layout. From this directory, name the maintained
source roots explicitly. This is a Bash example.

```bash
./gradlew :cli:installDist
cli/build/install/2pih4j/bin/2pih4j format --changed=all \
  annotations/src/{main,test}/java cli/src/{main,test,processTest}/java \
  conformance/src/{main,test}/java engine/src/{main,test,harness}/java \
  gradle-plugin/src/{main,test}/java syntax/src/{main,test,harness}/java
```

The explicit roots keep `samples/`, `src/test/fixtures/`, and the conformance corpus outside the format pass.
Those files are test data. Keep their bytes intact when formatting the implementation. Review the resulting
diff and repeat the command to verify it is stable. Findings that require a human explanation can still be
reported. [Java style and its rationale](style.md)

## Defect regressions

Every discovered defect requires an explicit automated test that reproduces the original failure and passes after
the fix. Name the case for the behavior it protects. Use the smallest representative input that reproduces the
defect, either inline in the test or in a fixture. For Java layout findings and repairs, add or extend the checked
input and expected-result fixtures so the regression is exercised through the front end as well. When both checking
and repair are affected, assert the diagnostic, the repaired output, and that a second repair makes no edits.
When a focused Java test exercises the same formatting case, load the input and expected Java files from the
sample pair. The source pair lets another implementation exercise the case without the Java test harness.
[Agent working rules](../AGENTS.md#working-rules) · [Sample workflow](../samples/README.md)

## Rule changes

For each rule change:

1. state the accepted and rejected source forms;
2. add focused tests using real parser behavior and verify qualified rules in the [isolated suite](harness-guide.md#test-one-rule);
3. keep diagnosis and repair independently testable;
4. verify unchanged-source fidelity, repaired-source reparse, and repair idempotence;
5. add an edge case to the [samples](../samples/README.md) when the rule has one, and review the expected result;
6. update the relevant current documentation;
7. report the exact checks run and their limits.

Publication is to the local Maven repository only: `./gradlew publishToMavenLocal`.
