# Samples

Edge cases of the rules, run by `SamplesTest` in the `cli` project. See the
[front ends design](../docs/specs/front-ends.md#samples).

- `input/<topic>/` holds the samples of a topic, with its settings in `humanizer.properties` if it needs any. A sample
  need not compile or even parse; one that javac cannot read must come back unchanged and be reported as not read.
- `expected/<topic>/` holds what repair makes of each sample, under the same path, and `report.txt`, what is left
  and what was not read.

`./gradlew :cli:test` repairs every topic into `cli/build/samples/<topic>`, never touching the samples, and compares
the results with `expected`. It reruns repair with the topic's settings to check that the output is stable.
After an intended change of behavior, `./gradlew :cli:updateSamples` rewrites
`expected`; review its diff before committing it.

To add a case, add a file under `input/<topic>/`, or a new topic directory, run `updateSamples`, and check that the
new expected file shows the right result.

A topic can apply different settings to existing Java inputs through `source-files.txt`. List the paths relative
to `samples/input`, one per line, with distinct basenames. The topic supplies its own `humanizer.properties`,
expected Java, and diagnostics. A topic can list its own inputs alongside shared files.

For a formatter-independent test, use the matching Java files under `input` and `expected` as a byte-for-byte
pair. Resolve the source paths through `source-files.txt` when present. Read `humanizer.properties` for the topic's
formatting options and use `baselines` when the topic calls for a comparison. The `report.txt` file records the
Humanizer-specific diagnostics. Point focused tests at these same files when they exercise the same formatting behavior.

## Recorded regressions

The front-end suite also repairs the conformance feature corpus and the javac quirk fixtures at an 80-column limit.
It checks that each parses, repairs without an engine error, and is byte-stable on the second repair. The focused
`regressions` topic covers flattened blocks and initializer braces, stray semicolons, enum commas, shared and
mixed-dimension arrays, numeric alignment, sibling indentation, adjacent annotations, comments at opening and
closing markers, and Javadoc margins. The engine's per-rule tests and conformance stress runs cover additional
variants and corpus-wide failures. [Harness guide](../docs/harness-guide.md)

The `key-value-pairs` topics cover map factories such as `Map.of` in each of their layouts, which were once repaired
like plain lists, one key or value per line. They cover `key-value-alignment` set to `required` and `preferred`, and
cover the pairs of literal keys that end other argument lists and arrays, numeric keys, and the lists that stay
plain. The `numeric-alignment` topic covers numbers aligned in packed lists and in lists with one number per line,
and `return-parentheses` covers return expressions and assigned values wrapped in parentheses when they span lines or
do not fit. It also shows an outer operator break that keeps a concatenation separator beside the next term and a
tighter-binding operand that gets parentheses of its own when split.

The `key-value-methods` sample shows a configured logger call whose keys and values are both strings.

The `java17-javac-boundaries` topic checks switch defaults and try-with-resources under the Java 17
compiler. The packaged-command suite compares the repairs with the same expected files and checks
them again after repair.

The `changed-lines` topic compares its input against [the baseline](baselines/changed-lines/Status.java).
Its [expected result](expected/changed-lines/Status.java) repairs the changed initializer and preserves the
existing line exactly. Repeating the sample's scoped repair must leave the output byte-stable.

The [explicit format example](format/input/Schedule.java) also supplies expected output for
[one selected line](format/expected/selected/Schedule.java) and [the whole file](format/expected/Schedule.java).
Its CLI test verifies that ordinary repair and skipping `whitespace-required` preserve the original alignment.
The [explanation strings](format/input/ExplanationFragments.java) show how whole-file formatting
[repacks existing fragments](format/expected/ExplanationFragments.java) with aligned quotes and trailing joins.
[Text block reflow](format/input/TextBlockReflow.java) supplies exact formatting and repair expectations
for the [opt-in conversion](format/expected/TextBlockReflow.java), [automatic prose selection](format/expected/automatic-text-blocks/TextBlockReflow.java),
[ordinary quotes](format/expected/quoted/TextBlockReflow.java), and [overflow repair](format/expected/repaired-text-blocks/TextBlockReflow.java).
The engine compiles the text block expectation with LF, CRLF and CR source endings and compares its values
with the original strings.

The focused coverage examples check Java constructs that require precise repair or preservation:

- `width-translated-argument` preserves a translated newline while making the other available breaks.
  `commented-type-clause` checks a width split before a comment-delimited type clause.
- `width-without-container` exercises compact Java source and an inline opening comment at the file's first declaration.
  `width-annotation-default` exercises a nested annotation that ends on the last line of the file.
- `width-operator-boundaries` exercises operator selection across a translated newline and the boundary of
  an assignment value. Its invalid assignment target is accepted by the parse-only source model and rejected by
  javac attribution. The exact expectation keeps the target intact.
- `indentation-on-opening-line` checks the reference line for a continuation whose unit begins on the body opener's line.
- `translated-javadoc-type-parameter` preserves a Javadoc tag with a Unicode-escaped closing angle and expands
  a separate tag whose closing angle is written directly.
- `unnamed-declarators` checks that splitting a declaration preserves the types and written names of unnamed
  variables. `multiline-unit-bodies` exercises one-line bodies belonging to continued statements and nested annotations.
- `paragraph-after-paired-markers` and `continuation-after-leading-comment` check isolation boundaries for
  paragraph separation and continuation indentation. `opening-delimiter-owned-braces` distinguishes movable
  braces from array rows and freestanding blocks.
- `comments-after-case-labels` and `continued-width-operands` exercise width repairs that preserve the
  attachment of comments and the grouping of expressions.

- `documented-members` checks that block and Markdown Javadoc separate documented siblings in enums, classes,
  interfaces and records. It also checks that the first body member and an uninterrupted run of plain constants
  keep their layout.
  `legacy-doc-comments` checks that triple-slash comments retain their layout under Java 17.
- `closing-groups` limits repair to marker grouping, case placement and indentation. It checks when closing
  markers can join, when their opening markers need separate lines, and where comments stay as markers or
  adjacent switch cases move.
- `javadoc-to-block`, `javadoc-to-markdown`, and `javadoc-tag-boundaries` exercise lists, headings, links, code
  fences, and module and serialization tags. The expected report records why a literal comment terminator
  prevents one conversion.
- `declaration-safety` keeps annotations on their original array level, reports shared declarations that would
  duplicate or detach a comment if split, and repairs unrelated declarations and overload groups.
  `indentation-only` checks that a repair limited to block indentation preserves other spacing.
  `list-and-statement-boundaries` preserves comments beside a separator and retains
  semicolons that serve as statement bodies or delimit the enum constants.
- `operator-spacing`, `modern-imports`, `alignment-boundaries`, and `long-line-boundaries` cover contextual
  operators, Java 25 module imports, hexadecimal suffixes, and the placement of comments on wrapped expressions.
  The additional pairs cover guarded `do` and `if` bodies with comments, a Markdown fence that runs to the end of
  its comment, enum separators, and wrapped conditions, loops, and literal separators.

The following samples exercise alternatives and refusal paths in specific rules. Their expected reports include
findings when a repair would disturb the source.

- `key-value-multiline-comments` starts keys and split values after the end of an attached multiline comment.
  `key-value-boundaries`, `list-layout-branches`, and `list-forbidden-comma` cover numeric columns, literal-key
  suffixes, comment-blocked separators, and trailing commas on arrays and enums.
- `block-and-brace-comments` tests which comments stay with an unbraced body or separator and splits three closing
  groups on one line. `own-line-array-brace`, `own-line-body-brace`, and `tab-block-branches` compare independent
  brace preferences, tab stops, and text block content.
- `annotated-long-lines`, `narrow-line-fallbacks`, and `operator-break-boundaries` exercise long annotations,
  resource and type lists, outer operators, and grouping around comments when a line cannot fit.
  `long-comment-placement` moves comments that fit on a line of their own and checks that oversized and
  multiline comments remain attached to their original code.
- `javadoc-tag-layout-safety` compares wrap behavior for prose and an indivisible word, preserving irregular
  margins and mixed line terminators. `documented-tag-branches`, `convert-doc-paragraphs`, and
  `legacy-markdown-setting` cover record and inherited tags, Markdown conversion, and Java 17 compatibility.
- `declaration-layout-branches`, `literal-space-policy`, `literal-and-terminator-boundaries`, and
  `remove-final-terminator` check modifier order, comments on overloads and imports, configurable spacing,
  literal control characters, and forced or prohibited line terminators. The stray semicolon between imports
  is a parser-recovery input. Its repaired output also compiles with javac.

Six additional topics exercise neighboring cases at the same rule boundaries.

- `declaration-attachment` checks when overloads and annotations can move, array brackets across comments or
  line breaks, an ordinary import from a package named `module`, and separation when the final line ends at EOF.
- `list-token-boundaries` checks signed minimum literals, floating-point suffixes, lambda bodies, and lists
  after `throws` and `permits`.
- `standalone-line-breaks` exercises the line-length rule on its own, including declaration clauses and
  nested operator expressions with short literals.
- `paragraph-and-marker-boundaries` checks that member and paragraph spacing keep comments with their source
  and that closing-marker repairs preserve text blocks.
- `key-value-width-boundaries` checks the fallback when decimal key alignment would exceed the width, comma
  placement blocked by a comment, and configured selectors with ordinary and expression receivers.
- `line-floor-boundaries` distinguishes breakable prose from preformatted text, Markdown fences, shell commands,
  and text blocks. The statistics tests read the same source file.

The source model and repair boundary samples reuse regular Java files as inputs:

- `structured-source-boundaries` covers compact and explicit record constructors, enum constant bodies, annotated
  arrays, and nested unnamed record patterns. The source model tests read the same files and assert token roles
  and byte-for-byte reconstruction.
- `cr-formatter-regions` uses carriage-return line endings. It repairs both surrounding declarations and preserves
  the marker lines and their protected declaration byte for byte.
- `case-and-marker-boundaries`, `empty-bodies-and-separators`, and `standalone-block-boundaries` exercise switch
  cases, comment-obstructed brace repairs, standalone bodies, enum separators, and semicolons that act as bodies.
- `operator-and-cast-edges`, `mixed-delimiter-expressions`, and `crowded-line-boundaries` check operator spacing,
  precedence, and wrapping when nearby comments or long operands constrain the possible breaks.
- `tag-section-layout-safety` and `javadoc-conversion-edges` cover generic tag signatures, tag margins, and
  Markdown lists, paragraphs, and fenced code.

Source preservation cases check exact spelling and behavior at boundaries recognized by javac:

- `escaped-signed-literals` preserves Unicode spellings in negative literals and the comments between a sign and its
  digits. The source-model test checks token roles and raw offsets in the same input file.
- `mixed-loop-arrays` preserves mixed dimensions in a `for` initializer, moves common brackets to the shared type,
  and splits an ordinary local declaration in the same file.
- `escaped-line-statements` preserves escaped line terminators, including one ending a line comment, while expanding
  nearby statements whose boundaries can be edited. The report records the unrepairable findings.
- `annotated-dimension-ownership` covers nested annotated dimensions and the type arguments of constructor and method
  references. `closing-array-and-switch-boundaries`, `pair-boundary-preservation`, and
  `tag-margins-and-inline-structure` check closing markers and separators, comments on paired arguments, and
  documentation whose tags can or cannot be reflowed safely.
- `qualified-module-directives` provides a compilable module with qualified exports and opens and two service
  providers. `conservative-line-breaks` checks width-limited repairs and leaves overlong constructs intact when no
  break can satisfy the configured limit.
- `blank-lines-in-tokens` removes redundant blank lines outside text blocks and comments. `statement-and-doc-expectations`
  checks list packing, `else if` bracing, single-line `do` loops, and documentation alignment in a compact source file.

The following cases use exact expected outputs and retained diagnostics for rule boundaries.

- [Automatic string reflow](input/string-reflow-auto/) contrasts prose with queries, markup, scripts, and
  embedded indentation. The [expected Java and findings](expected/string-reflow-auto/) show which source
  can be reflowed. [Composed strings](expected/string-reflow-composed/) exercise the default on joined prose,
  Unicode queries, markup, escaped syntax, dynamic operands, and URLs. [Escaped text block delimiters](expected/text-block-escaped-delimiters/)
  stay as written.
- [Comment reflow](input/comment-reflow-javadoc/) rewraps long documentation, [Markdown documentation](input/comment-reflow-markdown/),
  and [block and line comments](input/comment-reflow-plain/) between words, and keeps code examples, commented-out
  code, structure, block tags, directives and escapes with the reason in the report. The `comment-reflow-on` and
  `comment-reflow-off` topics run the same inputs in the other modes, and `comment-reflow-legacy-markdown` reads the
  Markdown input at source level 17. [Comment reflow design](../docs/specs/comment-reflow.md)
- [Encoded CR and LF near the width limit](expected/string-reflow-terminator-width/) check string splits.
  [Translated Javadoc tag gaps](expected/translated-javadoc-tag-gap/) and
  [Markdown block boundaries](expected/markdown-block-boundaries/) check what documentation the rules preserve.

- `annotation-line-boundaries`, `import-and-declaration-attachment`, and `declaration-file-identities` cover
  repairable and blocked annotation splits, import comments, mixed array declarations, and nonidentifier filenames.
- `width-inherited-headers`, `annotations-and-wide-headers`, and `width-moved-comments` check choices between
  declaration, expression, and statement breaks and preserve the intended attachment of comments around switch arms.
- `deep-width-candidates` checks the expected bytes and diagnostics for deeply nested continued calls. A focused test
  checks that repair finishes within ten seconds and that repeating it preserves the output.
- `package-and-type-annotation-layout`, `owned-continuation-layouts`, and `tab-and-paragraph-markers` exercise
  indentation around package annotations, anonymous classes, switch arms, and unbraced continuation lines.
- `constructor-and-literal-pairs` and `literal-pair-width-edges` distinguish paired suffixes, ordinary lists,
  and comments that block comma movement. `braces-and-multiline-comments`, `comments-and-keywords-cr`,
  and `bracing-compound-statement-bodies` keep comments and compound bodies attached through bracing.
- `line-comment-trivia`, `javadoc-margins-and-blocks`, `expanded-tag-boundaries`, and `documentation-refusal-and-records`
  check exact spelling or refusal diagnostics where trivia, tag margins, and preformatted content constrain repairs.
- `imports-after-multiline-comments` checks import sorting after the end of a multiline comment, including
  separating a static import from ordinary ones and keeping the comment text unchanged.

- `list-alignment-width` compares numeric rows that fit after alignment with rows that remain unchanged.
  `statement-placement-boundaries` and `body-comment-boundaries` check single-statement body indentation,
  braces that belong to expressions, and comments next to bracing decisions.

- `lexical-line-delimiters` and `return-operators-with-separated-trivia` check escaped line breaks and
  comments that prevent edits, including expected findings that remain.
- `pair-indentation-and-width` covers numeric key alignment, split pairs, and comments on a key's line.
- `width-after-annotated-spans`, `body-and-type-starts`, and `return-assignment-contexts` exercise ambiguity
  between declaration, body, and expression layout around narrow lines or nested scopes.
- `annotations-around-module-and-record`, `tags-crossing-source-lines`, `line-inside-comments`,
  `declared-members-with-block-comments`, `imports-with-contextual-names`, and
  `witness-spacing-and-terminators` check syntax boundaries and documentation attachment.

- `record-name-in-annotation` checks the exact missing component-tag diagnostic for a record referenced in its
  own annotation.
- `isolated-closer-line-guard`, `bracing-physical-comments`, and `width-of-literal-and-generic-spans`
  cover an isolated closing-marker refusal, a carriage return inside a body comment, and competing width breaks.
- `isolated-markers-close-together`, `isolated-multiline-body-braces`, `isolated-operator-line`, and
  `isolated-stray-semicolon` share the source and diagnostic expectations used by the individual rule tests.
- `ignorable-identifier-characters`, `documentation-lexical-boundaries`, and `source-grammar-branch-witnesses`
  exercise javac name spelling, annotations in compact records, and token ownership in nested constructions.
- `width-translated-breaks` and `width-after-inline-comment` exercise width repairs across raw and translated
  line ends. `spacing-by-token-role` checks spacing around punctuation used in several different constructs.
- `key-value-source-boundaries`, `declarations-at-lexical-boundaries`, and `list-units-and-boundaries`
  check split pairs, attached comments, and a declaration at end of file without a terminator.
- `indentation-with-annotations`, `vertical-paragraph-boundaries`, and `continuations-with-permits`
  check layout around annotations, comment attachment, and multi-line type lists.
- `javadoc-signature-boundaries` checks which block-tag descriptions can reflow while keeping complex signatures
  and references intact.

## [Maven Local Gradle sample](gradle/README.md)

After publishing the plugin from the repository root, substitute the printed version for `PUBLISHED_VERSION`.
Copy the sample to a separate directory if you want to inspect generated instructions or try repairs.

```sh
./gradlew -p samples/gradle -PhumanizerVersion=PUBLISHED_VERSION humanizerInit humanizerSkill humanizerStatistics humanizerCheck
./gradlew -p samples/gradle -PhumanizerVersion=PUBLISHED_VERSION build
```

The non-Java root supplies the shared configuration for `app`. The `library` module uses its own settings
file and a task-specific override, compiles an `examples` source set, and generates a build identity source.
The humanizer tasks can run before compilation and exclude that generated source after compilation by default. In a consuming build, run the equivalent commands with
its wrapper from its build root. [Installation and configuration](../docs/usage.md)
