# Java source model design

The model of a Java file that every rule reads: javac's tree, with every byte of the source around it.

## Goal

Read Java source exactly, with javac, and supply what javac leaves out.
- **What javac gives.** Its parser reads the file and positions its elements.
- **What javac leaves out.** It keeps no position for some keywords and delimiters, such as `else`, `(`, and `)`, and
  none for whitespace and comments. This design calls the text between the spans of javac's elements gaps, and reads
  them itself.
- **Where javac surprises.** Some of its spans are surprising: they start, end, or nest where the source does not.
  The design names each such quirk and handles it.
- **Editing.** Edits apply to the original text, so text that is not edited is never printed again.

The [technology choice](technology-choice.md) explains why this layer uses javac.

## Requirements

- **One file at a time.** A file is formatted without the other files of its project and without a class path.
- **Declines.** Fewer than 1 in 10,000 real project files may be declined, and the aim is none. Every declined file is
  reported with its reason.
- **One parser.** Only javac parses. No other parser library is used.
- **Exact bytes.** Text that is not edited is copied, never printed.
- **Checking and repair.** Checking stays separate from repair. Every repaired text is parsed again, and a second
  repair must change nothing.
- **Java versions.** The layer targets Java 17 bytecode. It parses source up to the version of the JDK it runs on.

## Placement

The layer is its own Gradle project, `syntax`, with Gradle path `:syntax`.
- **Main source set.** Package `com.twopiexpressions.humanizer.java.syntax`. It depends only on the JDK, and only on its public
  API: `javax.tools`, `com.sun.source.tree`, and `com.sun.source.util`. It needs no `--add-exports` or `--add-opens`.
- **`harness` source set.** Package `com.twopiexpressions.humanizer.java.syntax.harness`. It holds the components below for the
  conformance harness, and depends on the main source set and on `:conformance`. The engine never depends on the
  harness.
- **Releases.** The main source set compiles at release 17. The harness and test source sets compile at release 25,
  because `:conformance` does.
- **Independence from the harness's lexer.** The layer has its own gap lexer. It does not reuse the harness's
  `JavaLexer`, which stays an independent check of comments and literals.
- **Corpus.** `syntax/src/main/java`, `syntax/src/test/java`, and `syntax/src/harness/java` join the `humanizer-self`
  entry of `conformance/corpus.txt`.

## Parsing

- **Text.** Bytes are decoded in the encoding the front end gives, UTF-8 by default.
  - **Invalid bytes.** A file that is not valid in that encoding is declined, because its bytes could not be
    restored.
  - **Byte order mark.** A UTF-8 byte order mark is kept outside the text and restored when the text is encoded
    again.
- **javac.** `JavacTask.parse()` runs with `-source <level>` and `-proc:none`, without a class path, and never
  attributes.
  - **Not `--release`.** It opens the JDK's `ct.sym` archive for every task and never closes it.
  - **`-XDallowStringFolding=false`.** Without it, javac's parser folds a concatenation of string literals, such as
    `"a" + "b"`, into one literal. That literal's span covers the operators, line breaks, and comments between the
    parts, so the layer would see them as one token. This was found while building the indentation rules, after the
    gate results.
- **Source level.** The level comes from the front end. Without one, it is the running JDK's. A file that javac
  rejects at the running JDK's level is parsed again at level 8 before it is declined, because code written for Java
  8 may use names that later became keywords, such as `_`.
- **Rejected files.** A file javac rejects is declined with javac's first error. This includes unsupported source levels
  that javac rejects before producing a compilation unit. Diagnostics without a source position have no source excerpt.

## Elements and spans

- **Elements.** Each javac tree is an element, with its start and end from `SourcePositions`.
- **Elements without text.** An element without a position, or with an empty span, owns no text. Examples:
  - empty modifiers;
  - the `new` expression and type name that javac adds to every enum constant;
  - the implicit class of a compact source file;
  - the parameters that javac copies into a compact record constructor.
- **Shared trees.** A tree that javac reaches from two places is counted once, at its first visit.
  The unpositioned parameter copies in a compact record constructor are skipped with their borrowed children.
  Otherwise copied modifier trees could claim the same source as the annotations in the record header.
- **Nesting.** Spans nest by containment, not by javac's parent and child links. They are sorted by start ascending,
  then by end descending, then in tree order. The parent of a span is the smallest span that contains it.
- **Partial overlap.** A span that overlaps another without either containing the other is a layer defect.

## Gaps

An element's gaps are its span minus the spans nested in it. Its own tokens lie there:
- keywords, such as `if` and `else`;
- delimiters, such as `(` and `,`;
- operators;
- the names javac records without a position.

An outer element's span contains the spans of the elements inside it, so its gaps can lie between, before, or after
them. Where javac positions a construct differently from its tree, a gap can also hold tokens of another element.
These are the quirks below. The gap layer therefore parses gaps with its own gap parser, which knows what each
element's gaps may hold and recognizes the quirks.

## Gap lexer

The gap lexer turns each gap into tokens:
- runs of spaces, tabs, and form feeds;
- line terminators, LF, CR, or CRLF, each kept as it is;
- line comments, block comments, doc comments starting with `/**` (javac counts even `/**/` as one), and `///` lines;
- identifiers, including contextual keywords such as `var`, `record`, `yield`, `sealed`, and `module`;
- keywords;
- operators and separators;
- a Control-Z as the last character of the file.

Rules for particular cases:
- **Literals.** Each string, character, text block, and number has its own literal token. When javac folds a minus
  into a decimal integer, the source model gives the sign and adjacent trivia their own tokens. It locates these in
  the Unicode-translated text and records the original offset and spelling of each token.
  The literal token identifies a text block by the translated opening delimiter and retains the original quotes.
- **`non-sealed`.** It is lexed as three tokens, `non`, `-`, and `sealed`, and they are joined into one token when
  they are adjacent.
- **Closing angle brackets.** Outside the gap of an operator expression, `>` is always one token, even when another
  `>` or `=` follows. Type argument and type parameter lists therefore close one `>` at a time.
- **Unicode escapes.** They are translated before lexing, because an escape can spell a comment marker. Tokens keep
  their raw offsets and raw text.
- **Ignorable identifier characters.** A word's comparison value uses javac's spelling. It omits ignorable characters
  in the Basic Multilingual Plane and preserves supplementary characters carried by the parsed name. The original
  bytes and offsets remain available even when the spelling is a keyword such as `class`.
- **Anything else** in a gap is a layer defect: a quote, a digit, an unterminated comment, or an unknown character.

## Gap parser

- **A grammar for each element kind.** Each grammar states two things:
  - the order of the element's children, which javac's accessors identify. A method's children, for example, are its
    modifiers, type parameters, return type, receiver parameter, parameters, thrown types, default value, and body;
  - the tokens that each gap between the children may hold.

  The grammars follow the productions of the Java Language Specification. In this notation:
  - lowercase words are children;
  - quoted text is tokens;
  - `NAME` is a name that javac records without a position;
  - `[ ]` is optional, `( )*` repeats, and `|` is a choice.

  ```
  method:  modifiers ['<' type-parameter (',' type-parameter)* '>'] return-type NAME
           '(' [(receiver | parameter) (',' parameter)*] ')' ('[' ']')*
           ['throws' type (',' type)*] ['default' value] (body | ';')
  if:      'if' condition then ['else' else]
  ```
- **Roles.** The parser gives every token a role in its element. Examples are the method's name, the `(` that opens
  its parameters, a `,` between parameters, and the `else` of an `if`. Rules address tokens by role, and they find
  whitespace as the text between two tokens.
- **Owner.** A token's owner is the element whose grammar gives it a role. Usually that element's own gaps hold the
  token. For a quirk, another element's gap holds it.
- **Quirks.** When javac places a token in another element's gap, a named grammar alternative gives it a role in
  the intended element. Each alternative has a fixture, and the report counts how often it is used. An unnamed
  record pattern without a usable span is matched directly in the enclosing pattern's member list.
- **No match.** A gap that matches neither its element's grammar nor one of its quirks is a layer defect, and the
  file is declined.
- **Navigation.** Tokens are linked in text order. Each element knows its first and last token, and each token knows
  its owner and its role.
- **Kinds newer than Java 17.** The engine targets Java 17, so grammars are keyed by the kind's name. The few
  accessors newer than Java 17 are read by reflection, such as a case's labels and guard and a record pattern's parts.

## Known javac quirks

These were found in the corpus, as rare gap shapes or by the gate tests. The grammars handle the following shapes,
and the span builder handles the last two rows.

| Quirk | Example | Where javac puts the tokens |
|---|---|---|
| Enum constant | `LOWER_HYPHEN(CharMatcher.is('-'), "-") {` | javac adds a `new` expression and the enum's type name, without text. With arguments or a body, the span of the expression or the body starts at the constant's name. |
| Brackets after a name | `int b[]`, `int m()[]`, `int b @Dimension []` | The array type's span holds the name and, for a method, the parameter list. An annotation on a dimension can wrap the array type in an annotated type with the same span. |
| Brackets after a later variable's name | `int a, b[];`, `private int a, b @Dimension [];` | The array type's span starts at the shared type, so it contains the earlier variables, and it holds the name. When the first variable starts before the shared type, the layer widens the array type and its dimension annotation wrappers to start there. |
| Several variables in one declaration | `int a = 1, b = 2;` | Each later variable's span starts at the shared type, so it contains the earlier variables. Each variable but the last ends with the `,` after it. |
| Array creation with a further empty dimension | `new String[0][]` | The element type's span holds the dimension expressions. |
| Type annotation on varargs | `int @Nullable ... indexes`, `Class<?> @Nullable ... types` | The element type's span holds the annotation. |
| Annotation after a method's type parameters | `public static <T> @Nullable T m()` | javac lists it among the modifiers, but it lies after the modifiers' span. |
| Explicit type arguments of a call | `Collections.<T>emptyList()` | They lie inside the span of the method select. |
| Existing variable as a resource | `try (in; out)` | The resource's span includes the `;` after it. |
| `@interface` | `public @interface Q` | The `@` lies in the span of the modifiers. |
| Intersection cast | `(Runnable & Serializable) value` | The intersection type's span starts at the cast's `(`. |
| Type annotation in a qualified type | `java.lang.@Nullable Object` | The annotation lies inside the span of the member select. |
| Unnamed record pattern | `Point(_, int y)` | javac can give `_` an empty or reversed span. The enclosing pattern reads its keyword in the same order as javac's nested patterns. |
| Shared trees | record components and the parameters copied into a compact constructor | A tree reachable from two places is counted once. |
| Module declaration | `module m { }` | Its span runs to the end of the file, over the trivia after its `}`. |

A receiver parameter is not a quirk: its name, `this` or `Outer.this`, is an element of its own.

## Editing

- **Output.** The output is the original text with edits applied.
- **Edits.** An edit replaces a range of the original text that starts and ends at token boundaries. It may:
  - change the whitespace and line terminators between two tokens;
  - insert tokens, such as braces;
  - remove tokens;
  - move a comment.
- **Overlap.** Edits never overlap.
- **Unedited bytes.** They are copied unchanged, so a file without edits is reproduced byte for byte by
  construction.
- **After a repair.** The repaired text is parsed again by the layer before anything reads it. Lines and columns are
  computed from the edited text.

## Doc comments and types

- **Doc comments** are tokens. A rule that needs their structure uses javac's `DocTrees`, which gives positions inside
  the comment.
- **Formatting needs no types.** The layer never attributes. Recognizing the import-policy annotations will use javac's
  attribution, `JavacTask.analyze()`, with a class path that a front end provides. What it does without one is
  left to that rule's design.

## Self-checks

Every file passes these checks before any rule sees it:
1. javac parses it without an error.
2. Its spans nest.
3. Every gap lexes into the tokens listed above.
4. Every gap matches its element's grammar or one of its quirks, so every name javac records without a position gets
   its role.
5. The tokens and literals rebuild the text exactly.

A failure of checks 2 to 5 is a layer defect. The file is declined, with the check that failed and its line, and is
never formatted. Each layer defect found becomes a fixture and is fixed.

**Evidence from the decision.** Checks 1, 2, 3, and 5 were run over the whole corpus before the design, and check 4
was approximated.

## Harness components

The components register through `META-INF/services`. How to run them is in the
[harness guide](../harness-guide.md).
- **`gap-roundtrip`.** This transform builds the model, runs the self-checks, and rebuilds the text without edits. It
  returns `UNCHANGED` with the rebuilt bytes, so the harness's I1 compares them with the input. A file that fails a
  self-check is `UNSUPPORTED`, with the check as the detail.
- **`multiline-body-braces` and `gap-braces`.** A checker and its repair of the braces rule, as the
  [declarations and files design](declarations-and-files.md#multiline-body-braces) specifies it.
  They show the layer's editing. The repair is built from the layer's edits, and repeats passes with the harness's
  `RepeatedPasses` until nothing is left to repair.

## Gates and their evidence

The layer must pass these gates:

| Gate | Evidence |
|---|---|
| Byte-identical output when nothing is edited | `gap-roundtrip` over both tiers: no I1 failure, and declines below 1 in 10,000 real project files. |
| Comments, Javadoc, text blocks, Unicode, LF and CRLF | The same runs, which include the feature corpus with its fixtures for constructs that parsers get wrong. On the repair run, invariants I4 to I7. |
| Stable source ranges | Gate tests on the feature corpus and on fixtures with tabs, CRLF and CR-only line endings, a byte order mark, Unicode escapes, characters outside the Basic Multilingual Plane, and text blocks. For every element javac positions, the element's first and last tokens start and end at javac's positions, apart from the known quirks. For tokens javac does not position, such as `else`, `(`, and `)`, each fixture states the expected line, column, and role. |
| One narrow edit without unrelated reformatting | `gap-braces` with invariant I9, confinement. |
| Reparse and idempotence | I2 and I3 on the repair run. |
| Type attribution for the import-policy annotations | A gate test with javac's `JavacTask.analyze()`: a fixture library, from source and from a compiled jar, with a decoy of the same simple name. |
| Gradle integration without generated parser output in Git | No dependencies beyond the JDK and no JVM flags. The report records run time and memory, compared with the identity runs. |

## Tests

- **Unit tests** for:
  - each token kind, `non-sealed`, closing angle brackets, and Unicode escapes;
  - each element kind's grammar, with the roles it gives;
  - each known quirk, with its own fixture;
  - the retry at level 8;
  - editing.
- **Gap shapes.** A test runs over the feature corpus and lists every gap shape that no grammar or quirk accepts. That
  list must be empty.
- **Self-check tests.** Each check is tested on deliberately inconsistent spans, given through a package-private seam,
  because javac cannot be made to produce them from source.
- **Repair shapes.** Each shape of the repair has a test with exact output.
- **Fixtures.** The positions fixtures are in `syntax/src/test/fixtures/positions`. The feature corpus, including its
  fixtures for constructs that parsers get wrong, runs through `gap-roundtrip`.

## Out of scope

- Formatting rules other than `multiline-body-braces`, which is here only to show the editing.
- The rule, diagnostic, and repair interfaces, which the [rule engine](rule-engine.md) defines.
- Front ends, and recognizing the import-policy annotations.

## Risks

- **Constructs not in the corpus may be positioned in ways the layer does not expect.** The self-checks run on every
  file, so such a construct is declined and reported, never misformatted. It then gets a fixture and a fix.
- **A new JDK may change javac's trees or positions.** The self-checks catch this in the same way, and the corpus
  runs on the toolchain JDK.
- **A file without a source level may be valid only at a level between 8 and the running JDK's.** It would be
  declined. No such file exists in the corpus, and front ends normally know the project's level.
