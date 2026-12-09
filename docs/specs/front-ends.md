# Front ends design

The ways to run the [rule engine](rule-engine.md) on a code base. The `cli` project holds the
`2pih4j` command and the `Runner` that every front end shares; the `gradle-plugin` project holds the Gradle plugin
`com.2pi-expressions.humanizer.java`.

## What every front end does the same way

`Runner` does the work, so that the front ends cannot drift apart:
- **One run, one configuration.** All the files of a run share one configuration. When the maximum line length is
  `auto`, it is chosen from the statistics of all the files of the run that can be read, as the
  [code statistics](code-statistics.md) require; a run therefore covers a whole code base, not one file at a time.
- **Settings.** They have the contract's names, such as `max-line-length`, and `Settings` in the engine turns them
  into a configuration. They come from a settings file, then from the front end's own options, which win. An unknown
  name, or a value a setting does not take, is an error that lists what is accepted; a misspelled setting is never
  ignored.
- **Settings files.** Projects use `config/humanizer.yml` or its YAML and Java properties equivalents. Discovery and
  precedence are specified in the [settings reference](../usage.md#settings).
- **Files that are not read.** A file the source model declines, such as one javac cannot parse, is reported as not
  read and left unchanged. A file whose repair fails, which is a defect of the engine, is reported and left
  unchanged. Neither stops the run.
- **Reports.** Each finding comes with why its rule exists and what to do, from `Explanations`, so that a person or
  an agent learns the rule from the report. Text diagnostics use javac-style headers and carets. The JSON Lines
  form carries the position and explanations as fields. See the [diagnostic formats](../usage.md#diagnostics).
- **The JDK.** The engine reads Java with javac, which reads source levels only up to its own version: reading
  Java 25 needs JDK 25 or newer, and a JDK, not only a runtime. The engine's classes run on Java 17 or newer.

## Front-end commands

The [CLI reference](../usage.md#cli) covers commands, options, and exit codes. The [Gradle task
reference](../usage.md#gradle-tasks) covers check, repair, and skill installation. Gradle runs the engine in a worker
on the configured JDK. The skill task uses the check task's configuration and generates instructions without running
the check. It manages marked sections of instruction files and updates owned skills in place.

## Samples

`samples/input` holds edge cases by topic, each topic a directory with its own `humanizer.properties` if it needs
settings. Samples need not compile, or even parse: one that javac cannot read must come back unchanged and be
reported as not read. `SamplesTest` repairs each topic into `cli/build/samples/<topic>`, mirroring the input paths
with the `--out` behavior of `Runner`, so the samples are never changed, and compares each result and the topic's
report with `samples/expected`. After an intended change of behavior, `./gradlew :cli:updateSamples` rewrites
`samples/expected`, and the change shows in its diff.

## Tests

- **`MainTest`:** checking and repairing, in place and under `--out` with inputs left alone, a file that cannot be
  read, JSON, settings files and the command line's precedence, rule selection, and errors.
- **`SamplesTest`:** the samples, conformance feature corpus, and javac quirk fixtures.
- **`TwoPiHumanizerPluginTest`:** whole Gradle builds through TestKit: a failing check with explained findings, a repair, a
  passing check, a settings file with `ignoreFailures`, an unknown setting, subproject overrides, and managed skill updates.
