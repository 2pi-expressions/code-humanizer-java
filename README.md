# 2π Code Humanizer for Java

[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)
[![Build checks](https://github.com/2pi-expressions/code-humanizer-java/actions/workflows/check.yml/badge.svg)](https://github.com/2pi-expressions/code-humanizer-java/actions/workflows/check.yml)
[![Maven Central](https://img.shields.io/maven-central/v/com.2pi-expressions.humanizer/twopi-humanizer-java-cli)](https://central.sonatype.com/artifact/com.2pi-expressions.humanizer/twopi-humanizer-java-cli)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/com.2pi-expressions.humanizer.java?label=Gradle%20Plugin%20Portal)](https://plugins.gradle.org/plugin/com.2pi-expressions.humanizer.java)
[![GitHub Releases](https://img.shields.io/github/v/release/2pi-expressions/code-humanizer-java?sort=date&include_prereleases&label=GitHub%20Releases)](https://github.com/2pi-expressions/code-humanizer-java/releases)

**Code style is for people.** Compilers check syntax. Humanizer uses that syntax to preserve and improve the layout
people rely on to read, review, and maintain code.

Java layout helps a reader see what belongs together. A line break can hide the value paired with a key, and a
large formatting rewrite can bury the change you wanted to review. Code Humanizer checks Java for layout problems
and repairs the ones it can settle safely. Deliberate layouts that satisfy its rules stay as written.

[Why a Java Code Humanizer](docs/why.md) explains why the project exists, and
[how Java Humanizer helps people read code](docs/style.md) explains the style and the reasons for its choices.

From the [checkout layout below](#development-setup) with JDK 25, run `./gradlew :cli:installDist` and try
`cli/build/install/2pih4j/bin/2pih4j --help`. For a first check, pass `check path/to/File.java` to that command
using a Java file you know. The findings point to the applicable rule and explain the repair. The
[usage guide](docs/usage.md) shows how to preview and apply repairs. Use [Contributing](docs/contributing.md)
for a first change to Code Humanizer itself.

## Supported Java versions

| | Versions |
|---|---|
| Java source it checks and repairs | **Java 8 to Java 25**, read with javac's parser. javac reads source only up to its own version, so the newest source a run can read is that of the JDK running it, and javac 25 reads no source older than Java 8. Use `--source-level 17` to check or repair Java 17 source on a newer JDK. |
| Running `2pih4j` on a JVM | **JDK 17 or newer.** A JRE is not enough: the command reads Java with the JDK's own compiler. Use JDK 25 to read Java 25. |
| Running the native `2pih4j` executable | **No Java installation.** The executable carries javac 25 and reads Java 8 to 25. See the [CLI downloads](cli/README.md#download) for supported platforms. |
| Running the Gradle plugin | **Gradle 9**, which runs on JDK 17 or newer. When Gradle's own JDK is older than 25, the plugin runs Code Humanizer on a JDK 25 toolchain, which Gradle finds or provisions. |
| Using the annotations | **Java 8 or newer.** |
| Building Code Humanizer | **JDK 25** and **JDK 17** for packaged-command tests. Use the Gradle 9.9.1 wrapper. See the [release guide](docs/contributors/releasing.md) for Javadoc and the [CLI guide](cli/README.md) for native builds. |

The [design decisions](docs/decisions.md#java-versions) explain these limits.

## Review AI-generated Java

Have the agent check the files it changed. In a Gradle project using the plugin, preview the proposed edits with
`humanizerRepair --out build/humanizer-preview`. Run `humanizerRepair` to apply them and `humanizerCheck` to check
the result. The rule findings explain what still needs attention. Your usual tests and code review cover the
behavior of the generated change. [Agent skill](skills/humanizer-java/SKILL.md)

The Gradle plugin is `com.2pi-expressions.humanizer.java`.
The [formatting contract](docs/formatting-contract.md) documents what files are checked and what changes a repair can make.

Contributors and agents also read [AGENTS.md](AGENTS.md). See the [documentation index](docs/README.md).

## Projects

| Project | Artifact | Contents |
|---|---|---|
| [`annotations`](annotations/README.md) | `twopi-humanizer-java-annotations` | Import-policy annotations, an independent public API on Java 8. [Contract](docs/annotations.md) |
| [Syntax](syntax/README.md) | `twopi-humanizer-java-syntax` | The parsed tree and the original bytes between its elements. |
| [Engine](engine/README.md) | `twopi-humanizer-java-engine` | Formatting rules, checks, repairs, and line statistics. |
| [Command line](cli/README.md) | `twopi-humanizer-java-cli` | The `2pih4j` command and the shared runner. |
| [Gradle plugin](gradle-plugin/README.md) | `twopi-humanizer-java-gradle-plugin` | Tasks for using Humanizer in a build. |
| [Conformance](conformance/README.md) | Local module | A pinned corpus, invariants, and stress runs. |

The five implementation artifacts use the Maven group `com.2pi-expressions.humanizer`. Java source uses the
package prefix `com.twopiexpressions.humanizer` so the package components are valid Java identifiers. `version-line.properties` owns the deliberate
major/minor line; the build derives patch distance, unique build id, completeness, source branch/state, authority,
trigger and series using the Gradle Build Identity plugin. The full identity appears during build
configuration and in the artifact manifests.

Use the formatter through the `2pih4j` command or the Gradle plugin. The syntax, engine and CLI JARs
support those entry points and their Java interfaces may change. The annotations artifact has its
own [public contract](docs/annotations.md).

## Development setup

Use Gradle with JDK 25. Gradle can provision the toolchain required for Javadoc through
the toolchain resolver. Put the required checkouts in one parent directory under these names.

```text
workspace/
    code-humanizer-java/
    gradle-build-identity/
    gradle-java-conventions/
```

Check out the sibling repositories listed in [build-inputs.json](build-inputs.json).
[Gradle Build Identity](https://github.com/2pi-expressions/gradle-build-identity) · [Gradle Java Conventions](https://github.com/2pi-expressions/gradle-java-conventions)

Run Gradle from the code-humanizer-java checkout.

## Build

Use JDK 25 and the checked-in wrapper, from this directory:

```sh
./gradlew build
./gradlew publishToMavenLocal
```

`build` compiles and tests every project and repairs the [samples](samples/README.md), comparing them with their
expected results. The project's [configuration](config/humanizer.yml) enables string reflow for its maintained Java
sources. The samples carry their own settings and expected layouts. For additional read-only testing on Java
projects you choose, see [the local corpus](docs/harness-guide.md#test-local-projects). The corpus and
stress runs are explicit verification tasks covered by the [harness guide](docs/harness-guide.md).

The ordinary build tests the packaged command with javac from JDK 17. Gradle can provision that
JDK through the toolchain resolver. To run just the packaged tests with another JDK, use
`./gradlew :cli:processTest -Phumanizer.processTestJava=21`.

## Use in a Gradle build

Apply `com.2pi-expressions.humanizer.java` from the Gradle Plugin Portal alongside the `java` plugin.
The [usage guide](docs/usage.md#install-in-a-gradle-build) shows the version declaration and how to try a source checkout.

Put shared settings such as `indent: 4` and `max-line-length: 120` in `config/humanizer.yml`; each subproject can
have its own file. `humanizer { setting("max-line-length", 120) }` overrides a setting in a build script. All
settings, defaults, and task options are in the [configuration reference](docs/usage.md#settings).

Run `./gradlew humanizerSkill` to set up agent instructions. Modules share one build-level skill. Run
`./gradlew humanizerCheck` before compiling edited Java, and `./gradlew humanizerRepair` to apply the available
repairs. The [Gradle sample](samples/gradle/README.md) has a non-Java root and two Java subprojects.

## Command line

Get `2pih4j` from **Assets** on the [Releases page](https://github.com/2pi-expressions/code-humanizer-java/releases).
Choose the release file that names your operating system and CPU. See [CLI downloads and installation](cli/README.md#download).
Build the launcher from a checkout with `./gradlew :cli:installDist`, under `cli/build/install/2pih4j`, or one runnable jar
with `./gradlew :cli:allJar`. Both run on a JDK. For a standalone executable that needs no Java installation, build
`./gradlew :cli:nativeCompile` with GraalVM; it is written to `cli/build/native/nativeCompile/2pih4j`. Every form
runs without Gradle and reads the same settings files. The [command-line module](cli/README.md) shows how to build
and qualify the native executable, and the [command-line guide](docs/usage.md#cli) how to use the command.

[License](LICENSE) · [Attribution](NOTICE)

## Behind the project

[How Code Humanizer for Java came to be](docs/provenance.md)

[Build and release](docs/contributors/releasing.md)
