# Using the 2π Code Humanizer

Run the modern Gradle plugin with Gradle 9 and a JDK 25 toolchain. The same engine is available as the standalone
[`2pih4j` command](installation.md). The [formatting contract](formatting-contract.md) explains the rules and the
layouts they accept.

## Install in a Gradle build

Choose the version listed for the plugin on the
[Gradle Plugin Portal](https://plugins.gradle.org/plugin/com.2pi-expressions.humanizer.java).
Set the plugin version in the consuming project's `settings.gradle.kts`:

```kotlin
pluginManagement {
    plugins {
        id("com.2pi-expressions.humanizer.java") version providers.gradleProperty("humanizerVersion").get()
    }
}
```

Set `humanizerVersion` in the consuming project's `gradle.properties` or pass `-PhumanizerVersion=<published-version>`.
In the `build.gradle.kts` of each Java project that should use the 2π Code Humanizer:

```kotlin
plugins {
    java
    id("com.2pi-expressions.humanizer.java")
}

humanizer {
    setting("max-line-length", 100)
}
```

Apply the plugin at the build root as well for the build-level tasks. A root that aggregates Java subprojects only
needs `id("com.2pi-expressions.humanizer.java")`. The `humanizer` block is optional.

To try a checkout, use `pluginManagement { includeBuild("/path/to/code-humanizer-java") }` with an unversioned
plugin declaration. To test Maven resolution locally, run `./gradlew publishToMavenLocal` from the checkout, add
`mavenLocal()` to the consumer's plugin repositories, and use the exact version printed by the publishing build. The
[Gradle sample](../samples/gradle/README.md) uses Maven Local and demonstrates shared settings, an override in a Java module, a custom source set, and generated Java.

## Gradle tasks

| Task | Behavior |
|---|---|
| `humanizerInit` | Creates `config/humanizer.yml` at the build root when the shared settings file is absent. Preserves an existing file byte for byte. |
| `humanizerCheck` | Checks the Java source sets, reports findings, and normally fails if it finds a violation or can't read a file. Gradle's `check` depends on it. |
| `humanizerRepair` | Applies unambiguous repairs and reports remaining findings. With `--out <directory>`, writes preview copies instead. |
| `humanizerStatistics` | Reports physical and enforced line widths, exemptions, and file counts using each Java project's check settings. |
| `humanizerSkill` | Routes Java modules to one build-level skill. It also runs in empty Java projects. |
| `humanizerRules` | Lists rule IDs, explanations, and fixes. |
| `humanizerSettings` | Lists setting names and accepted values. |
| `humanizerHelp` | Lists the Gradle tasks and common options. |
| `humanizerVersion` | Prints the installed version. |

```sh
./gradlew humanizerInit humanizerRules humanizerSettings humanizerHelp humanizerVersion
./gradlew humanizerStatistics
./gradlew :library:humanizerStatistics
./gradlew :library:humanizerStatistics --format markdown
./gradlew :library:humanizerCheck --format json --report-directory build/reports/rollout
./gradlew :library:humanizerRepair --out build/humanizer-preview --brief
```

The unqualified source tasks select all matching Java projects. On a non-Java root with the plugin applied,
`:humanizerStatistics` also aggregates the Java modules. A qualified module task analyzes just that module.
Each module prints a plain-text report and saves it as `build/reports/humanizer/statistics.txt`.
Pass `--format markdown` to a module's statistics task to print Markdown and save `statistics.md` instead.

From the build root run `./gradlew humanizerSkill` to update the managed instructions of applicable modules.
Use `./gradlew :library:humanizerSkill` to update one module. Both commands use a single build-level
`.agents/skills/humanizer-java/SKILL.md`. The task preserves an existing linked canonical skill and its provider
adapters. If the build has no links, it installs one skill. The marked blocks in `AGENTS.md`, `CLAUDE.md`
and `GEMINI.md` route to the same skill. The task reports a conflicting root skill or malformed block and
preserves handwritten text outside its markers.

The shared instructions use the module's qualified check and repair tasks. Module-specific configuration
stays in its settings and Gradle overrides. Changing layout rules takes effect on the next check. Run
`humanizerSkill` again to refresh the managed guidance after changing the project structure or upgrading the
plugin.

## Gradle source selection and command options

By default, check, repair, and statistics use the Java in every source set, including `main`, `test`, and
custom sets such as `examples`. Default scans use existing files and exclude the project's configured Gradle build
directory, including ANTLR output and generated identity classes registered as Java sources there. They run without
compiling or running source generators. To format existing generated files under that directory, opt in explicitly.

| CLI option | Gradle equivalent |
|---|---|
| Java paths | `humanizer.sources.setFrom(fileTree("src"))` replaces the default selection for the module. |
| `--exclude <glob>` | `humanizer.exclude("src/examples/**")` applies an Ant-style pattern relative to the Java project. Use it for generated Java outside the build directory as well. |
| Selecting generated sources | `humanizer.includeGenerated.set(true)` includes registered sources under the build directory after generation. |
| `--config <file>` | `humanizer.configFile` or the task's `configFile`. |
| `--set`, `--source-level`, `--encoding`, `--rules`, `--skip-rules` | Use the shared Gradle settings below. |
| `--format text\|json` | `humanizerCheck` and `humanizerRepair` accept `--format text\|json` for console diagnostics. Both report files are always written when the task runs. |
| `--report <file>` | `--report-directory <directory>` places both report files in the selected directory. Their names are fixed per task. |
| `--brief` | `--brief` on check or repair omits explanatory notes from the text report. |
| `repair --out <directory>` | `humanizerRepair --out <directory>` writes all selected files into a preview directory. The task's `outputDirectory` property does the same. |

Gradle resolves relative output and report directories against the Java project running the task. Preview copies
follow the source paths relative to the Gradle build root. Use a dedicated destination such as
`build/humanizer-preview`. For sources outside the build root, previews use the file name and reject collisions.
Use the project's shared source selector to keep check, repair, statistics, and skill aligned.

## Repair or format changed lines

For code edited by humans or by multiple developers or agents, prefer a Git baseline. `head` compares the
working files with the last commit, including staged and unstaged changes. `index` compares the working files
with their staged versions. Both write to the working tree and leave the index alone.

```sh
2pih4j repair --changed=head --full-on=never src
2pih4j repair --changed=index --spillover=minimal --full-on=never
./gradlew humanizerRepair --changed=head --full-on=never
```

With a Git baseline and no paths, the CLI selects Java files under the current directory. Gradle uses the
module's selected sources. Both include nonignored new Java files. Use the same options on `2pih4j check` or
`humanizerCheck` for scoped diagnostics. `max-line-length: auto` uses the selected files with changed lines.

| Selection | CLI example |
|---|---|
| Entire files, the default | `2pih4j repair src` |
| One-based, inclusive ranges | `2pih4j repair --lines src/Foo.java:14-19,27 --lines src/Bar.java:7` |
| Before and after files | `2pih4j repair --compare Foo.before.java Foo.java` |
| Relative paths in before and after trees | `2pih4j repair --before-tree before after` |

Repeat `--compare` for additional pairs. Gradle accepts pairs as `--compare before=after` and resolves pairs
and ranges relative to the Java project. Its baseline tree mirrors paths relative to the build root. A missing
baseline tree entry is treated as a new file. Comparisons select surviving lines whose contents changed, including
the final line if its terminator was added or removed. Deletion-only changes and switches between LF, CRLF, and CR
have no changed lines in the working file.

`--spillover=strict`, the default, preserves outside lines and reports repairs that cross the boundary.
`--spillover=minimal` applies repairs within the selection first. When surrounding changes are needed, it chooses
the next related repair with the fewest extra original lines. A line counts once even if it becomes several.
Use `--full-on=never` when a partial run must stay partial.

The following settings can promote partial work to a whole file. They count nonblank lines starting at the
`package` declaration, or from the start of a file without `package`. A blank or modified line ends an unchanged run.

| Setting | Default | Effect |
|---|---:|---|
| `full-on` | `both` | Promote for `both`, `repair`, `format`, or `never`. A check uses the repair policy. |
| `full-change-percent` | `75` | Promote when the changed percentage reaches this value. `100` disables it. |
| `full-unchanged-max` | `10` | Promote when the longest unchanged run is at most this many lines. `0` disables it. |
| `full-unchanged-percentile` | `75` | Nearest-rank percentile of unchanged run lengths. |
| `full-unchanged-percentile-max` | `3` | Promote when the percentile run length is at most this value. `0` disables it. |
| `full-trigger` | `or` | `or` requires one enabled criterion. `and` requires every enabled criterion. |

For code edited entirely by AI agents, use whole-file reformatting after each edit when the project explicitly
states that merge conflicts are unconcerning. Run `2pih4j format --changed=all src` or
`./gradlew humanizerRepair --reformat --changed=all`. Reformatting applies the standard repairs, normalizes
optional alignment around operators, and repacks eligible strings. Record the project's choice in `AGENTS.md`
or its equivalent.
[Changed-line design](specs/changed-lines.md)

## Settings

Use `config/humanizer.yml` in the Java project directory. A subproject can have its own
`<subproject>/config/humanizer.yml`. Gradle uses the subproject's file if present and otherwise looks in the build root.
It reads one file per project. The CLI looks from its working directory up to the nearest Git root, or filesystem
root outside Git. For a subproject with its own settings, run the CLI from that subproject or pass `--config`.
Use a separate CLI invocation for each settings scope.

Within each directory, discovery checks `config/humanizer.yml`, `config/humanizer.yaml`, then `config/humanizer.properties`.
For existing projects it also checks `.humanizer.yml`, `.humanizer.yaml`, `.humanizer.properties`, `humanizer.properties`,
`humanizer.yaml`, and `humanizer.yml`, in that order. Either `--config` or Gradle's `configFile` can select a specific file.
File contents are UTF-8. YAML is flat with one `key: value` per line, optional quotes and `#` comments.
Properties use Java properties syntax. The sample's [root configuration](../samples/gradle/config/humanizer.yml)
and [subproject configuration](../samples/gradle/library/config/humanizer.yml) are both used by the sample build.

Read values in this order, with later layers winning by key:

1. Built-in defaults.
2. The selected settings file.
3. In Gradle, the `humanizer` extension followed by overrides on the individual check or repair task. In the CLI, use
   `--key=value` or `--set key=value`.

All shared keys work as `setting("key", value)` or via the `settings` map on the Gradle extension and tasks.
The typed Gradle properties in the first table are aliases. If you set both forms at the same Gradle layer, the
typed property wins. `2pih4j settings` lists accepted names and `2pih4j rules` lists rule IDs.

| Shared key and CLI option | Typed Gradle alias | Values | Default |
|---|---|---|---|
| `source-level` | `sourceLevel` | Java release, or `0` to infer it | Gradle: the lowest `--release` among the source sets' compile tasks, else the Java toolchain version or source compatibility. CLI running JDK with Java 8 fallback. |
| `encoding` | `encoding` | JVM charset name | `UTF-8` |
| `rules` | `rules` | Comma-separated rule IDs. Use a list in typed Gradle form. | Empty, meaning all rules. |
| `skip-rules` | `skipRules` | Comma-separated rule IDs. Use a list in typed Gradle form. | Empty. Applies after `rules`. |

| Option | Name | Values | Default |
|---|---|---|---|
| Indentation unit | `indent` | a number of spaces, or `tab` | `4` |
| Continuation indentation | `continuation` | `0`, `1`, or `2` indentation units | `0` |
| Maximum line length | `max-line-length` | a number of characters, or `auto` | `auto` |
| Opening brace of a body on its own line | `body-brace-own-line` | `allowed` or `avoided` | `avoided` |
| Opening brace of an array initializer on its own line | `initializer-brace-own-line` | `allowed` or `avoided` | `avoided` |
| Line that cannot be made to fit | `unfittable` | `unchanged`, `improve`, or `extreme` | `unchanged` |
| Reflow overlong constant string expressions | `string-literal-reflow` | `off`, `auto`, or `on` | `auto` |
| Prefer text blocks during string reflow | `string-literal-text-blocks` | `on` or `off` | `off` |
| Rewrap long comment lines between words | `comment-reflow` | `off`, `auto`, or `on` | `auto` |
| Numeric alignment in packed lists, lists with one number per line, and key-value lists | `numeric-alignment` | `on` or `off` | `on` |
| Alignment of key-value pairs, such as the arguments of `Map.of` | `key-value-alignment` | `required` or `preferred` | `required` |
| Additional calls whose entire argument list alternates keys and values | `key-value-methods` | comma-separated Java method selectors | empty |
| Trailing comma of a multi-line array initializer or enum constant list | `trailing-commas` | `required`, `forbidden`, or `any` | `required` |
| Parentheses around a `return` expression that spans lines | `return-parentheses` | `on` or `off` | `on` |
| Parentheses around an assigned value that spans lines | `assignment-parentheses` | `on` or `off` | `on` |
| Tab width, for measuring lines | `tab-width` | a number of columns | `4` |
| Blank lines | `blank-lines` | `indented` or `empty` | `indented` |
| Space inside an array initializer's braces | `space-in-initializer-braces` | `required`, `forbidden`, or `any` | `required` |
| Space inside a one-line body's braces | `space-in-block-braces` | `required`, `forbidden`, or `any` | `required` |
| Space inside parentheses that hold expressions | `space-in-expression-parentheses` | `required`, `forbidden`, or `any` | `forbidden` |
| Space inside parentheses that hold declarations | `space-in-declaration-parentheses` | `required`, `forbidden`, or `any` | `forbidden` |
| Space inside an annotation's parentheses | `space-in-annotation-parentheses` | `required`, `forbidden`, or `any` | `forbidden` |
| Space inside a cast's parentheses | `space-in-cast-parentheses` | `required`, `forbidden`, or `any` | `forbidden` |
| Space inside angle brackets | `space-in-angle-brackets` | `required`, `forbidden`, or `any` | `forbidden` |
| Space inside index brackets | `space-in-index-brackets` | `required`, `forbidden`, or `any` | `forbidden` |
| Space after a cast | `space-after-cast` | `required`, `forbidden`, or `any` | `required` |
| Split declarations of several variables | `split-declarations` | `on` or `off` | `off` |
| Variables of different array dimensions in one declaration | `mixed-array-declarations` | `allowed` or `forbidden` | `forbidden` |
| Empty method bodies | `empty-method-bodies` | `allowed` or `commented` | `allowed` |
| Empty constructor bodies | `empty-constructor-bodies` | `allowed` or `commented` | `allowed` |
| Line terminator at the end of a file | `final-newline` | `forced`, `allowed`, or `prohibited` | `allowed` |
| Blank lines allowed in a row | `max-blank-lines` | a number, at least 1 | `1` |
| Require tags in existing Javadoc | `javadoc-tags` | `on` or `off` | `on` |
| Diagnose separated overloads and constructors | `check-overloads` | `on` or `off` | `on` |
| Allow repair to move separated overloads and constructors | `reorder-overloads` | `on` or `off` | `off` |
| Layout of prose block tags in Javadoc | `javadoc-block-tag-layout` | `auto`, `compact`, or `expanded` | `auto` |
| Form of documentation comments | `javadoc-form` | `kept`, `block`, or `markdown` | `kept` |

The default `auto` wraps overlong prose and gives likely embedded code, scripts, and queries their existing
literal spelling. It checks the value of a complete constant concatenation, including URLs and syntax that span
literal boundaries. Use `string-literal-reflow: on` in `config/humanizer.yml` or `--string-literal-reflow=on`
on the command line to allow reflow of any supported constant string. Choose `off` to keep literal spellings.
Both enabled modes keep the decoded Java value. [Constant string reflow](specs/long-lines.md#constant-string-reflow)

Set `string-literal-text-blocks: on` or use `--string-literal-text-blocks=on` to prefer a Java text block
when the source level is at least 15, the value ends in LF, and the block fits. The reflow mode still decides
which values are eligible. Existing text blocks keep their contents and line breaks.
[Text block reflow](specs/long-lines.md#text-block-reflow)

`comment-reflow` decides which long comment lines repair rewraps between words. The default `auto` rewraps
documentation comments, `/** */` and `///`, and block and line comments that read as prose; `on` also rewraps plain
comments that do not; `off` keeps every comment as written. Only the long line's paragraph changes, and lines that
fit are never joined. Code examples, commented-out code, tables, headings, the block tags that
`javadoc-block-tag-layout` lays out, tool directives, and Unicode escapes stay as written, and the line-length
finding names the reason and what to do instead. Use `comment-reflow: off` in `config/humanizer.yml` or
`--comment-reflow=off` to keep comments as they are. [Comment reflow](specs/comment-reflow.md)

For a layout-only adoption, set `javadoc-tags: off` and `check-overloads: off`. Block-tag formatting in
`/** */` comments still uses `javadoc-block-tag-layout`. Use `compact` for single-line tags when they fit or
`expanded` for separate signature and description lines.
[Javadoc layout details](specs/comments-and-javadoc.md#javadoc-block-tag-layout)

A `Map.of` call, or a similar map factory, that spans lines puts each pair on a line of its own with the values
aligned, numbers on their decimal points or on the right, or each key and each value on a line of its own when
aligned pairs do not fit. So does any argument list or array initializer that ends in two or more pairs whose keys
are distinct literals of one type, such as `format(template, "name", name, "count", count)`; the elements before the
pairs take a line each. Numeric keys align like numbers, and so does a list written one number per line. With
`key-value-alignment: preferred`, pairs without alignment are used when only they fit.
[Key-value lists](specs/list-rules.md#key-value-lists)

An array initializer or enum constant list whose closing marker begins its line ends with a comma by default, so
that adding an element changes no other line; `trailing-commas: forbidden` removes such commas, and `any` accepts
either. A line break at an operator such as `&&` or `+` goes before it. When a long expression has an outer
operator, repair prefers the lowest-precedence operator before opening delimiters inside its operands. It can open
those delimiters first if the extra indentation from an operator break would prevent a term from fitting. A short
literal can stay on the line with the next term at the same precedence when both fit, as in
`+ '.' + String.valueOf(table)`. This preference applies during repair of long lines. Existing layouts that fit
can keep the literal on its own line.
[Trailing commas](specs/list-rules.md#rules) [Operators](specs/continuations.md#operators)

With `return-parentheses: on`, the default, a `return` expression that continues on lines of its own is written
between `return (` and `);`, its lines one unit deeper. Repair adds the same parentheses when splitting a long
return at an outer operator or when opening existing blocks cannot make it fit. Set it `off` to use the normal
continuation indentation. `assignment-parentheses`, also `on` by default, does the same for a declaration's
initializer or an assignment's value, as `= (` and `);`.
[Return and assignment parentheses](specs/continuations.md#return-and-assignment-parentheses)

With `check-overloads: on`, separated groups produce findings.
Set `reorder-overloads: on` as well to allow repairs that move declarations. Existing `skip-rules` entries still work.

`max-line-length=auto` uses widths from the selected, readable files. Code contributes its physical width and
breakable comments contribute the width of their indivisible content. The calculation omits exempt lines and
statistical outliers, then chooses the smallest common limit that fits 99.9% of the remaining widths, or rounds up
to a multiple of ten. The fallback is 120 columns when there are no eligible widths.

Statistics show physical nonblank widths, including text-block content, and a separate distribution at the effective
limit. They explain why long lines are exempt and report the counts of selected, analyzed, and declined files.
The estimated shortest feasible limit comes from the code breaks considered by the checker. Exempt content does
not raise it. Use equivalent source selection, source level, and shared settings for CLI and Gradle comparisons.

Gradle also exposes these options on the extension and relevant tasks:

| Gradle property | Purpose and default |
|---|---|
| `configFile` | Picks a file explicitly. By default, uses discovery. |
| `javaLauncher` | Selects the JDK that runs 2π Code Humanizer. Defaults to the Gradle JDK when new enough, or a Java 25 toolchain for Java sources up to 25. |
| `ignoreFailures` | Reports findings without failing `humanizerCheck`. Defaults to `false`. |
| `reportDirectory` | Sets a check or repair task's output directory. Defaults to `build/reports/humanizer` in that project. |

For Kotlin DSL, [the sample subproject](../samples/gradle/library/build.gradle.kts) shows
`tasks.named<HumanizerCheck>("humanizerCheck")` with an override. Set a value in `humanizer` or in the settings file
when both check and repair should use it. A task-only override affects that task.

## CLI

Build the launcher with `./gradlew :cli:installDist` and use `cli/build/install/2pih4j/bin/2pih4j` on your path,
or build a runnable jar with `./gradlew :cli:allJar` and run `java -jar cli/build/libs/2pih4j-<version>-all.jar`.
Both need a JDK 17 or newer, and at least as new as the source level. The standalone executable that
`./gradlew :cli:nativeCompile` builds with GraalVM needs no Java installation and reads Java 8 to 25; see the
[command-line module](../cli/README.md) for the platforms it is qualified on.

```sh
2pih4j init
2pih4j check src
2pih4j repair src
2pih4j check --format json src
2pih4j statistics src
2pih4j statistics --format markdown --report build/reports/line-lengths.md src
2pih4j skill src
```

| CLI command or option | Behavior |
|---|---|
| `init` | Writes a commented `config/humanizer.yml` template if no settings file exists in the current project. Optional `--out <file.yml>`. |
| `skill [paths]` | Installs the agent instructions and skills in the current directory. Pass Java source paths to calculate an automatic limit. Use `--out <directory>` to write only `SKILL.md`. |
| `statistics <paths>` | Shows line-length statistics and the suggested automatic limit. |
| `--config <file>` | Selects a settings file explicitly. |
| `--source <level>` | Alias for `--source-level`. |
| `--exclude <glob>` | Skips matching files under each supplied directory. Repeatable. |
| `repair --out <directory>` | Writes repaired and unchanged files under the output directory. |
| `--format text\|json` | Check, repair, and format diagnostics default to plain text. JSON contains one object per line. |
| `statistics --format text\|markdown` | Statistics default to plain text. Choose Markdown to render or share a report. |
| `--report <file>` | Writes the report to a file and prints a short message. |
| `--brief` | Omits explanatory notes in text diagnostics. |
| `--<name>=<value>` | Gives any setting by its name, as `--set <name>=<value>` does. `2pih4j settings` lists the names. |
| `help [command]`, `<command> --help` | Shows the usage of the command line or of one command, with the options that command takes. |

Each command accepts only its own options. `check` has no `--out`, and `statistics` takes neither `--brief` nor
selection options such as `--lines`. A command refuses an option or argument it does not take, a missing value and
an unknown setting before it reads any source. It then prints the reason and a pointer to its `--help`. A repeated
option is allowed: a later setting wins, and repeated `--rules` or `--skip-rules` selections accumulate. `--`
ends the options, so that a later argument beginning with a dash is read as a path.

CLI exit codes are `0` for a clean run, `1` for findings, `2` for usage or configuration errors, and `3` when
a Java file is declined or a repair fails.

## Diagnostics

The text report uses javac-style headers, `path:line: warning: [rule] message` for findings and
`path:line: error: message` for a parse or repair error. When a source position is available the report includes
the source line and a caret. Findings normally include `why:` and `fix:` lines. Gradle paths are relative to the
build root for sources inside it and absolute for sources outside it.

Gradle writes `check.txt` and `check.json`, or `repair.txt` and `repair.json`, under `build/reports/humanizer`
in the relevant project. The JSON reports are JSON Lines. Findings include numeric `line` and `column`, a rule ID,
and `repairable`, `why`, and `fix` fields. Positioned parse errors also include the line and column.
