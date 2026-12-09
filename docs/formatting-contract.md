# Formatting contract

The 2π Code Humanizer treats source layout as a set of valid human choices, not one canonical rendering.

## Checking

A checker diagnoses a violated rule with a precise source range and explanation. It must not classify a merely
different valid layout as invalid. Syntax, comments, and literal content must be distinguished before applying a
layout rule.

Each finding carries three things, for the person or the agent that reads it: what is wrong at that place, why the
rule exists, and what to do about it, whether or not repair can do it. Agents write much of the code a checker reads,
so a finding should teach the rule, and the next code then follows it.

**Regions left unformatted.** The lines from a comment that holds `@formatter:off` to the next comment that holds
`@formatter:on`, or to the end of the file, are neither checked nor repaired. Both marker lines are included,
using the file's physical LF, CRLF, or CR line boundaries. These are the markers that Eclipse,
IntelliJ IDEA, and spring-javaformat honor. A finding outside such a region whose repair would change it is reported
as not repairable. Generated code that is regenerated at build time and not checked in belongs in a source tree of
its own, which is not given to the checker at all; generated code that is checked in is formatted like any other.

## Repair

Repair is narrower than formatting:

1. change only a diagnosed invalid region;
2. make a repair only when at least one permitted result is known and the selected result does not rewrite
   unrelated valid layout;
3. leave the source byte-for-byte unchanged when no repair applies;
4. preserve program meaning, comments, Javadoc, literal contents, and the file's line-ending convention;
5. reparse the result and require a second repair pass to make no change;
6. when repair repeats passes until nothing is left to repair, remember every state the passes produce. A pass that
   returns to an earlier state, including the input, closes a cycle. Passes that still change the source after a bound
   do not settle. Both are reported as defects and leave the working file unchanged. Defective rules and valid rules
   that undo each other's results can cause such cycles.

The long-form Java style rationale, including no automatic continuation indentation and block-marker placement,
is maintained in [the Java guide](java-guide.md). The rules convert that prose into explicit diagnostics and
falsifiable examples without narrowing the accepted layouts accidentally. The principles every language's
implementation shares are the repository's
spirit of formatting.

Repair defaults to entire files. A caller may supply [changed lines](usage.md#repair-or-format-changed-lines)
and control whether a related repair may change surrounding lines. Explicit reformatting also normalizes optional
operator spacing. Both operations apply the same source-preservation and reparse requirements.

## Terms

- **Token.** A keyword, name, literal, operator, or delimiter: the code, as opposed to trivia.
- **Trivia.** What lies between tokens: spaces, tabs, line breaks, and comments.
- **Space.** One or more spaces or tabs between two tokens on the same line. A line break, a line's indentation, and
  comments are not space. "No space" means the two tokens touch.
- **Indentation.** The spaces and tabs before the first token or comment of a line.
- **Blank line.** A line that holds nothing but spaces and tabs, outside text blocks and comments.
- **Line break.** A line terminator: LF, CRLF, or CR.

## Configuration

The [configuration reference](usage.md#settings) lists the shared keys, values, and defaults for the CLI, Gradle,
and settings files.

**Continuation indentation `0`** is the 2π Code Humanizer paragraph style: a wrapped line continues at the indentation of
the line it continues. **`1` and `2`** are the traditional styles, with `2` the common double indent. The continuation
indentation is added once for all continuation lines of a statement or declaration, never cumulatively per wrap: a
style that adds it again at each further break is not supported. Nested content adds its own indentation relative to
the line its block opens on, and the body of a statement relative to the statement's first line.
Lines that open or close a block are not continuation lines. When continuation indentation is greater than `0`, the
vertical separation that the Java guide requires around multi-line paragraphs becomes optional.

For example, Jetty indents the `{` that continues a declaration, and so the whole block, one unit too deep for
continuation indentation `0`:

```java
    private static final byte[] BYTE_TABLE =
        {
            0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            ...
        };
```

With continuation indentation `0`, it is:

```java
    private static final byte[] BYTE_TABLE =
    {
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
        ...
    };
```

With opening braces of array initializers on their own line `avoided`, the default, the first line is
`private static final byte[] BYTE_TABLE = {`.

**Opening brace on its own line.** With `allowed`, both brace placements are valid, as the Java guide explains: a `{`
on its own line is a line-wrapped end of line. With `avoided`, guideline 10 applies. Bodies and array initializers have
separate settings. The value is `avoided` and not `forbidden`, because some braces begin a line anyway: one that
begins an element of a list, a statement, or a member, and one with a comment before it.

**Blank lines.** With `indented`, a blank line is indented as a line of code in its place would be. With `empty`, it
holds nothing; that saves a few bytes, and some editors then lose the indentation where code is added.

**Spaces.** Spaces go just inside braces, those of array initializers and of bodies written on one line, but not
just inside parentheses, angle brackets, or the brackets of an index. An empty pair of brackets holds no space. Two
braces of the same kind next to each other on one line take no space between them, as in the double-brace initializer
`new ArrayList<>() {{` and in closing braces that close together, `}}}`. The places are in the
[whitespace rules design](specs/whitespace-rules.md#configurable-spaces).

**Empty bodies.** With `commented`, an empty method or constructor body holds at least a comment that says why it is
empty. Every other empty block always does.

**Split declarations.** With `on`, repair gives each further variable of a declaration such as `int a, b;` a
declaration of its own, as the [declarations design](specs/declarations-and-files.md) describes.

**Numeric alignment in packed lists** applies guideline 11's alignment where it causes no other violation, to packed
lists and to lists written one number per line, and so aligns the numeric keys and values of a key-value list with a
pair on each line (guideline 4).

**Key-value alignment.** With `required`, the default, a key-value list that spans lines has its pairs on lines of
their own with aligned values, or, when those do not fit, its keys and values on lines of their own (guideline 4).
With `preferred`, pairs without alignment come between the two, when aligned pairs do not fit but they do.

**Key-value methods.** Use `key-value-methods` to supply the Java names of additional methods whose entire
argument list alternates keys and values. Names are case-sensitive and comma-separated. The default is empty.
See the [key-value list rules](specs/list-rules.md#key-value-lists) for matching examples.

**Trailing commas.** With `required`, the default, an array initializer or a list of enum constants whose closing
marker begins its line ends with a comma after its last element (guideline 4). With `forbidden`, none ends with one.
With `any`, either is accepted.

**Return parentheses.** With `on`, the default, a `return` expression that continues on lines of its own is wrapped
in parentheses, `return (` ending its first line and `);` beginning its last. Repair also adds them when it breaks a
long return at an outer operator or when opening existing blocks cannot make it fit (guideline 5). The expression's
lines then read as block content in every continuation style. With `off`, return expressions use the configured
continuation indentation.

**Assignment parentheses.** The same for an assigned value, a variable's initializer or the right side of an
assignment statement, compound ones too: with `on`, the default, it is written between `= (` and `);` when it
continues on lines of its own, including when repair breaks it at an outer operator. An array initializer
after `=` is a block already and is left alone. With `off`, assigned values are laid out like any other.

**Line that cannot be made to fit** decides what repair does with a line over the maximum length when the candidate
breaks of guideline 5 cannot make it fit:
- `unchanged` reports the line and leaves it as it is.
- `improve` also applies the candidate breaks that shorten it, and still reports it. This is a deliberate exception
  to repair rule 2, because the result is not yet valid.
- `extreme` is `improve` with additional candidates, taken only after all others: a break before an opening
  delimiter, `(`, `[`, `<`, or `{`. A break before `{` remains excluded while opening braces on their own line are
  `avoided`. A break before `,` is never a candidate.

**Maximum line length.** The limits seen in practice are commonly 80, 120, 132, or 160 characters, but any limit is
possible. The value `auto`, the default, chooses the limit from the statistics of all the source files being
checked, never of each file alone; see [Code statistics](#code-statistics).

## Layout guidelines

These guidelines complete the Java guide's principles. Each becomes a diagnostic, with accepted and rejected examples,
when its rule group is implemented. The examples use the defaults.

1. **Blocks.** A pair of `{}`, `()`, `[]`, or `<>` whose content spans lines is a block. Its content is indented one
   unit deeper than the line that opens it. Additional indentation is allowed and is inherited by nested blocks.
   Some constructs act as blocks without delimiters, pseudo-blocks, and their content is indented the same way: the
   statements of a `case`, a body of `if`, `else`, `for`, `while`, or `do` that is not a block, the statement of a
   label, and the list of types after `implements`, `extends`, `permits`, or `throws`, whose items are indented one
   unit from the line of the keyword.
2. **Opening and closing markers.** A block's content takes one of three forms:
   - on one line with both markers: `if (a && b) {`;
   - on one line of its own, between a line that the opening marker ends and a line that the closing marker begins;
   - spread over lines of their own between those two lines.

   So when the content spans lines, or does not share the opening marker's line, the opening marker is the last code
   on its line, and the closing marker begins a line, with the indentation of the line that holds the opening marker.
   Whitespace and comments do not count as code. Blocks opened on one line that close together (guideline 3) count as
   one, as in `run(() -> {` … `});`, and so does a text block, whose opening `"""` always ends its line. Each of these
   is accepted, a line break at an operator going before it (guideline 23):

   ```java
   if (a && b) {        if (               if (
       run();               a && b             a
   }                    ) {                    && b
                            run();         ) {
                        }                      run();
                                           }
   ```

   and this is not:

   ```java
   if (a
           && b) {
       run();
   }
   ```

   In a block that holds a single unit between markers on lines of their own, such as a condition, the unit's
   continuation lines may keep the indentation of its first line, as above: the closing marker, not indentation,
   shows where the unit ends. In a list of several elements, and among statements, a continuation line is indented
   by the continuation indentation, so that it is not read as an element or a statement of its own.
3. **Markers opened together close together.** Blocks opened on one line close together on one line, at that line's
   indentation. When their content does not allow that, they are not opened on the same line. A line may close only
   blocks opened on itself and on at most one other line. Each of these is accepted, with every guideline applied:

   ```java
   run(map(            run(                run(
       1                   map(                a,
   ));                         1               map(
                           ),                      1
                           2                   )
                       );                  );
   ```

   When only line breaks and a trailing comma lie between the closing markers of blocks opened together, the comma
   goes and the markers close together, as in the first form. Otherwise the blocks are opened on separate lines, as in
   the second. An element before a block that spans lines, such as `a` in the third, takes a line of its own by
   guideline 4.
4. **One element per line in a multi-line list.** When the elements of a list span lines, each element is on its own
   line, the first one too, and the separating comma ends its line. A closing and the next opening marker, such as
   `), (`, `], [`, or `}, {`, do not share a line in such a list. Packed lists of many short elements are the exception
   (guideline 11). The lists are those of arguments, parameters, record components, annotation arguments, array
   initializers, type arguments and parameters, resources, enum constants, and the types after `implements`,
   `extends`, `permits`, and `throws`; the [list rules design](specs/list-rules.md) has the full
   inventory. One list does not mix forms: a call does not keep one element on its opening line while another spreads
   across lines.

   ```java
   go(ready, run(alphabet, betamax, gamma));   // one line

   go(                                         // compact
       ready, run(alphabet, betamax, gamma)
   );

   go(                                         // expanded
       ready,
       run(
           alphabet, betamax, gamma
       )
   );
   ```

   **Key-value lists.** The arguments of a map factory such as `Map.of` alternate keys and values. So do the last
   elements of any argument list or array initializer that two or more pairs end, whose keys are distinct literals of
   one type, a primitive type other than `boolean` or `String`, each followed by a value that is not a literal like
   it, as in `format(template, "name", name, "count", count)`. When such a list spans lines, a pair is the unit, not an
   element, and the elements before the pairs take a line each. The pairs take the first of these layouts that fits:
   each pair on a line of its own with the values aligned after the longest key, and keys or values that are all
   numbers aligned as guideline 11 aligns them; with `key-value-alignment` `preferred`, each pair on a line of its own
   without alignment; and otherwise each key and each value on a line of its own, each value one unit deeper than its
   key. The pairs fit when each key and each value is written on one line and every pair's line
   fits the maximum length. The [list rules design](specs/list-rules.md#key-value-lists) names the factories. At a
   maximum line length of 50:

   ```java
   Map.of(                Map.of(
       "one",       1,        "source-level",
       "eleven",   11,            "a release number, or 0 to infer it",
       "hundred", 100         "encoding",
   )                              "a JVM charset name"
                          )
   ```

   **Trailing commas.** A list that Java lets end with a comma, an array initializer or a list of enum constants, ends
   with one when its closing marker begins its line, so that an element added or moved after the last one changes no
   line but its own. A list on one line, and enum constants whose `;` follows the last one on its line, do not take
   one; nor does a list whose last element closes together with it (guideline 3). The setting can forbid trailing
   commas instead, or accept either:

   ```java
   String[] names = {       enum Level {
       "alpha",                 LOW,
       "beta",                  HIGH,
   };                       }
   ```

   A body written on one line, such as <code>{ a(); b(); }</code>, may hold several statements only when everything
   fits on that line, the statement or declaration it belongs to included. Otherwise it is expanded, one statement per
   line, and repair never writes the one-line form.
5. **Long lines break at structural boundaries.** Repair can open a block such as `()`, `[]`, `{}`, or `<>`, brace a
   single-statement body, or split an expression at an operator. The enclosing block opens before repair splits its
   contents. Within an expression, an outer operator takes priority over delimiters inside its operands. A returned
   or assigned expression split at an outer operator gets parentheses around the whole expression when the
   corresponding setting is on. Parentheses may also help when a long returned or assigned expression has no outer
   operator and opening its existing blocks cannot make it fit. In both cases the parentheses preserve Java's
   grouping. A call with long arguments and no outer operator can open its argument list directly.

   ```java
   InvocationAttribution attribution = new InvocationAttribution(
       requestId,
       new InvocationChain(
           List.of(
               new InvocationHop(
                   Optional.of("principal:alice"),
                   InvocationEvidenceKind.AUTHENTICATED,
                   "authentication:1"
               )
           )
       )
   );
   ```

   Particular cases follow the same principle. Things that are like each other are kept together, and things that are
   not alike are separated, as far as a long line requires:
   - **Type declarations.** If the `extends` or `implements` list does not fit on the declaration's line, the line
     breaks before `extends` or `implements`.
   - **Lists without delimiters.** Some lists, such as an `extends` or `implements` list, are not delimited blocks.
     They act as blocks whose delimiters take no space, and wrap as if they had them. A list that does not fit on one
     line has one item per line, never several, and never a varying number per line. Their keyword, when it begins a
     line, is indented like the declaration. When such a list spans lines, its invisible end marker stands at the
     start of the line after its last type, aligned with the keyword, and the body's `{` continues it there, as a `{`
     continues the line of a closing `)`. The brace keeps the body's first line apart from the types:

     ```java
     class Parser
     implements
         Closeable,
         Iterable<Token>
     {
     ```

     This is the place where a body's `{` begins its line even when opening braces on their own line are `avoided`.
   - **Type arguments and resources.** Generic type arguments (`<`…`>`) and the resource specification of
     try-with-resources (`(`…`)`) are blocks under the same rules, and so are line-break opportunities.
   - **Annotations.** If a declaration's annotations do not all fit on one line with its other modifiers, its type,
     and its name, none of them stays on that line. They all go on the lines before it. This is taken before any
     annotation's own arguments are spread, which happens only when the annotation alone does not fit. An annotation
     spread across lines shares neither its first nor its last line with other annotations or code; comments may share
     them.

   **Strings.** The default `string-literal-reflow=auto` can rebuild overlong ordinary quoted strings and supported
   constant concatenations when their complete decoded values look like prose. Code syntax, query clauses, and
   structured indentation can preserve the whole expression. A concatenation whose value is unknown keeps its
   literal parts. Choose `on` for every supported constant string or `off` to keep literal spellings. Reflow favors
   breaks outside URLs and preserves the exact Java value. Repair tries reconstruction after moving a trailing
   comment and before applying structural breaks. Explicit formatting also aligns and packs existing multiline
   concatenations, including those whose lines already fit. With `string-literal-text-blocks=on` at Java 15
   or later, reflow prefers a text block when the value ends in LF and its rows and delimiters fit.
   [Constant string reflow](specs/long-lines.md#constant-string-reflow)

   **Where a long line breaks.** Structural breaks are taken in two phases, each in order of precedence, until the line
   fits:
   - **Phase A, blocks and expressions.** Open enclosing blocks before their contents. Outside an operator
     expression, eligible blocks are taken from right to left. An opened block keeps its content on one indented
     line when it fits and otherwise allows each list element a line of its own. When an expression has an operator
     outside the blocks opening on the line, break at that operator before opening delimiters inside its operands.
   - **Phase B, spans.** Then come the breaks that are not at block delimiters, also by precedence and generally
     from right to left. A span is a run of like things. A keyword such as `extends` or `implements` may announce
     it; a declaration's annotations or its modifiers form spans without one. A span acts as a block whose delimiters
     take no space (see lists without delimiters, above). The block rule therefore applies to it, and recursively
     inside it.
   - **Operator breaks within phase A.** Choose the lowest-precedence operator at the expression's current
     level. Among operators of equal precedence, choose the last that leaves the preceding line within the limit,
     or the first if none does. Shift the break before a literal when the literal and the following term in the
     same binary operator chain fit together at the continuation indentation. A conditional breaks before both
     `?` and `:`. If an operand of a lower-precedence operator still needs its own operator break and the lower
     operation already spans lines, the operand can be wrapped in parentheses and broken as its own block. See the
     [long lines design](specs/long-lines.md#candidate-breaks) for the exact choices and the
     [checked return example](../samples/expected/return-parentheses/Returns.java) for `+ '.' + String.valueOf(table)`.

     ```java
     int sum = (                  boolean ready = (
         alphabet + betamax           (
         - gamma + delta                  alpha && betamax
     );                                   && gamma
                                      )
                                      || delta
                                  );
     ```

     The examples use a limit of 28 columns. Their source lines are `int sum = alphabet + betamax - gamma + delta;`
     and `boolean ready = alpha && betamax && gamma || delta;`.
   - **Not candidates.** No break is placed before `,`, `<`, `(`, or `[`, or after a lambda's `->`. Such a break saves
     a character or two and breaks the continuity that the other guidelines keep. A break before `{` is a candidate only while opening
     delimiters on their own line are `allowed`. When no candidate is left, failing is better than an arbitrary
     break: the line is reported, and the setting for a line that cannot be made to fit decides whether repair
     changes it at all.

   **Notation.** In the examples below, `[c]` marks a candidate break at its position, and `c` is its code. All
   breaks with the same code are applied together, at once. A repeated code therefore does not mean equal
   precedence; it means one group of breaks. A code with a `?` suffix marks a group's inner breaks, which are also
   applied together; applying them also applies the group without the suffix. For a block, the group without the
   suffix gives the compact form, and the inner breaks give the expanded form. Lower numbers are taken first.

   A position may carry several codes, as `>[A4][B1][B5]` does below. Each code is a separate reason to break there.
   The position breaks as soon as any one of its codes is applied, whether or not it needs the break itself, because
   applying a code breaks every position that carries it. Breaking a position for one code does not apply its other
   codes, so nothing cascades. When `A3` takes the compact form, for example, the line breaks after the `>,` that
   ends `A3`, but the other `B4?` positions do not break, and neither does `implements[B4]`. A position receives one
   line break, however many of its codes are applied.

   A type declaration, with its Phase B breaks numbered in the order the longer example below sets:

   ```java
   @SomeAnnotation[2]public[4]class[5]Utf8StringBuilder[1]implements[3]CharsetStringBuilder[3]{
   ```

   The break before `{` ends the `implements` span, so it belongs to that span's group, as `B5` ends the `extends`
   span below.

   A longer declaration with every break applied. Codes starting with `A` are Phase A, and codes starting with `B`
   are Phase B:

   ```java
   @Annotation1([A8]
       ANNOTATION1_ARG1,[A8?]
       ANNOTATION1_ARG2[A8]
   )[A8]
   @Annotation2([A7]
       ANNOTATION2_ARG1,[A7?]
       ANNOTATION2_ARG2[A7]
   )[A7]
   @Annotation3([A6]
       ANNOTATION3_ARG1,[A6?]
       ANNOTATION3_ARG2[A6]
   )[A6][B3]
   public[B8]
   final[B6]
   class[B7]
   VeryExtremelyLongClassName<[A5]
       TypeArg1,[A5?]
       TypeArg2,[A5?]
       TypeArg3[A5]
   >[A5][B2]
   extends[B5]
       VeryExtremelyLongSuperclassName<[A4]
           TypeArg1,[A4?]
           TypeArg2,[A4?]
           TypeArg3[A4]
       >[A4][B1][B5]
   implements[B4]
       VeryExtremelyLongInterfaceName1<[A3]
           TypeArg1,[A3?]
           TypeArg2,[A3?]
           TypeArg3[A3]
       >,[A3][B4?]
       VeryExtremelyLongInterfaceName2<[A2]
           TypeArg1,[A2?]
           TypeArg2,[A2?]
           TypeArg3[A2]
       >,[A2][B4?]
       VeryExtremelyLongInterfaceName3<[A1]
           TypeArg1,[A1?]
           TypeArg2,[A1?]
           TypeArg3[A1]
       >[A1][B4]
   {
   ```

   Its source line is:

   ```java
   @Annotation1(ANNOTATION1_ARG1, ANNOTATION1_ARG2) @Annotation2(ANNOTATION2_ARG1, ANNOTATION2_ARG2) @Annotation3(ANNOTATION3_ARG1, ANNOTATION3_ARG2) public final class VeryExtremelyLongClassName<TypeArg1, TypeArg2, TypeArg3> extends VeryExtremelyLongSuperclassName<TypeArg1, TypeArg2, TypeArg3> implements VeryExtremelyLongInterfaceName1<TypeArg1, TypeArg2, TypeArg3>, VeryExtremelyLongInterfaceName2<TypeArg1, TypeArg2, TypeArg3>, VeryExtremelyLongInterfaceName3<TypeArg1, TypeArg2, TypeArg3> {
   ```

   - `A1` to `A5` are the type-argument blocks. Each fits on one line, or takes the compact or the expanded form.
   - `A6` to `A8` are the annotations' argument lists, under the same rule. It applies equally to the type parameters
     before a method's return type, to method parameters and arguments, and to other blocks.
   - `B1`, `B2`, and `B3` break before the start of a span: `implements`, `extends`, and the run of modifiers after
     the run of annotations.
   - `B4` and `B5` are the `implements` and `extends` spans as blocks. Inside them, all the rules apply again. As for
     a delimited block, the break that ends a span belongs to the group without the suffix.
   - `B6`, `B7`, and `B8` are rarely needed: between the last modifier and the kind keyword, between the kind keyword
     and the name, and between modifiers.

   **Comments that make a line too long.** When a line's code fits but a comment that ends it does not, the comment
   moves to a line of its own, so the code is not broken for it. It stays in the block it is in. It goes before the
   first line of the unit the line's code ends, such as the statement that `});` ends, which may be lines above; when
   that unit does not begin its line, the line is split first, after the opening marker of the block that begins
   earlier on it. A comment after an opening marker that ends its line belongs to that block and becomes its first
   line. A blank line goes before the moved comment, so that it reads as a heading of the line rather than as a remark on
   the code above, unless a blank line, a comment, or the opening marker of the block comes before already. Splitting
   `long c, // first` and `d; // second` into two declarations whose lines do not fit gives:

   ```java
   // first
   long c;

   // second
   long d;
   ```

   **Comment text.** The default `comment-reflow=auto` rewraps a comment line that is too long between words, in
   documentation comments, `/** */` and `///`, and in block and line comments that read as prose. Only the long
   line's paragraph changes, from that line on: the words it no longer holds continue on the paragraph's next line
   when the long line ends in the middle of a phrase, and otherwise take a line of their own. Lines that fit are never
   joined, so a deliberate break stays. Inline tags, HTML tags, Markdown code spans and links, and URLs are never
   split, and new lines keep the paragraph's margin and the hanging indentation of list items and block tags. Code
   examples, commented-out code, tables, headings and other structure, the block tags that `javadoc-block-tag-layout`
   lays out, tool directives, and Unicode escapes are kept as written, and the finding says which reason applies.
   Choose `on` to also rewrap plain comments that do not read as prose, or `off` to keep every comment as written.
   [Comment reflow](specs/comment-reflow.md)

   **Lines exempt from the limit.** Some lines cannot be shortened without changing their content, and are not
   reported: `package` and `import` lines, which are never wrapped; lines of text blocks; lines of `<pre>` sections and
   Markdown code fences in comments; comment lines that begin with `$ `, a shell command meant to be copied; and comment
   lines whose longest unbreakable unit, such as a URL, is over the limit.

6. **Method chains.** A line that starts with `.` continues a call chain and is a continuation line:

   ```java
   relationship.roles().stream()
   .filter(Role::active)
   .forEach(this::notify);
   ```

   With continuation indentation `2`, the `.` lines are indented by two units instead. A `return`, or an assigned value,
   holds such a chain between `return (` or `= (` and `);` with return and assignment parentheses on, the default,
   where its lines are block content:

   ```java
   return (
       relationship.roles().stream()
       .filter(Role::active)
       .findFirst()
       .orElseThrow()
   );
   ```
7. **Indentation characters.** Indentation uses the configured unit only.
8. **Horizontal alignment** that improves readability is allowed.
9. **Continuations stay visible.**

   **Rule.** Some keywords continue the statement before them: `else`, `catch`, `finally`, and the `while` that
   ends a `do` statement. Such a keyword never begins a line. Whitespace, indentation, and comments before it on its
   line do not count: it must not be the first code on its line. It ends the line on which the preceding part ends:
   - after the closing brace of a block: `} else {`, `} else if (...) {`, `} catch (IOException e) {`,
     `} finally {`, or `} while (running);`;
   - after the preceding statement in a one-line statement: `if (ready) start(); else wait();` or
     `do step(); while (running);`.

   **Rationale.** A continuation keyword at the start of a line reads as a new statement. An edit, such as inserted
   lines, a moved block, or a merge, can then separate it from the statement it continues without anyone noticing.
   On the line where the preceding part ends, the keyword is visibly a continuation.

   **Consequence.** If keeping the keyword on that line pushes the line over the maximum line length, the statement
   must become multi-line (guideline 5), its bodies then require braces, and the keyword follows a closing brace:
   `} else {`, `} else if (...) {`, or `} while (...);`. A `{` after the keyword may still begin the next line
   while opening delimiters on their own line are `allowed`.
10. **Opening delimiters stay with what they open.** Applies when opening braces on their own line are `avoided`, the
    default, separately for bodies and for array initializers.

    **Rule.** A block's opening delimiter does not begin a line; it ends the line of the code that introduces the
    block, such as a declaration, `static`, `try`, `else`, or `=`. Whitespace, indentation, and comments before it on
    its line do not count. The one exception: the delimiter may begin a line when the first code before it, again
    ignoring whitespace and comments, is another opening block delimiter, and the closing delimiters of the two end on
    the same line. This guideline places only the opening delimiter. The elements of a multi-line list, which may
    themselves be blocks, are placed by guideline 4 and the compact and expanded forms of guideline 5, so a brace that
    begins a list element, such as a row of a multidimensional array initializer, keeps its line. So does a brace that
    begins a statement or a member, such as a block statement or an instance initializer: no code before it introduces
    it. A body's brace after a type list that spans lines, such as an `implements` list over several lines, begins its
    line, aligned with the list's keyword (guideline 5).

    **Rationale.** The same as for continuation keywords (guideline 9): a delimiter on the line of the code that
    introduces it identifies clearly what it opens.

    **Example.** Jetty's

    ```java
    public class Utf8StringBuilder implements CharsetStringBuilder
    {
    ```

    is repaired to

    ```java
    public class Utf8StringBuilder implements CharsetStringBuilder {
    ```

    and its static initializer

    ```java
    static
    {
        try
        {
            ...
        }
        catch (NoSuchMethodException | IllegalAccessException e)
        {
            throw new RuntimeException(e);
        }
    }
    ```

    to the following, where joining `catch` to the closing brace is guideline 9:

    ```java
    static {
        try {
            ...
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }
    ```

11. **Packed lists.** A list of many short elements written several to a line, such as a lookup table, is an exception
    to guideline 4 and stays packed. Repair does not pack a list that is not packed, and does not repack one. A comma
    is followed by a space or ends its line, here as everywhere. Repair keeps the number of elements on each line,
    because it may be meaningful, such as a table's row width, even where the last line holds fewer.

    **Numeric alignment.** When every element is a number literal, the elements are aligned in columns: on the
    decimal point, or on the right for integers, ignoring a type suffix such as `d` or `L`. This applies only if it
    causes no other violation, such as a line over the maximum length. A list written one number per line, which is
    not packed, is aligned the same way, as one column:

    ```java
    long[] powers = {        double[] weights = {
           1L,                    0.5,
          10L,                   12.25,
         100L,                   -3,
        1000L,               };
    };
    ```

    The numbers of a key-value list with a pair on each line, such as `Map.of("one", 1, "hundred", 100)` spread over
    lines, are aligned the same way after the longest key, and so are its keys when they are all numbers (guideline 4).
12. **Annotations and modifiers stay where they are.** Annotations are not moved past modifiers, nor modifiers past
    annotations, so a type annotation written next to its type, as in `public static @Nullable String name()`, stays
    there. Each contiguous run of annotations and each contiguous run of modifiers is a span of its own (guideline 5).
    Within a run of modifiers, the modifiers follow the order of the modifier productions of the Java Language
    Specification, which it calls customary: §8.1.1 for classes, §8.3.1 for fields, §8.4.3 for methods, §8.8.3 for
    constructors, §9.1.1 for interfaces, and §9.4 for interface methods. Merged, the order is `public`, `protected`,
    `private`, `abstract`, `default`, `static`, `final`, `sealed`, `non-sealed`, `transient`, `volatile`,
    `synchronized`, `native`, `strictfp`. Of `final`, `sealed`, and `non-sealed`, at most one can appear, as can at
    most one of `abstract` and `default`. A module's `requires` takes `transitive` before `static` (§7.7.1). Modifiers
    form a set in the compiler's tree, so their order does not change the program.
13. **Blank lines.** A blank line is indented as a line of code in its place would be: like the next line that is not
    blank, or one unit deeper when that line closes a block. With blank lines configured `empty`, it holds nothing.
    Blank lines inside text blocks and comments belong to them and are not judged.
    **No more than one blank line in a row.** One blank line separates sections; more say nothing more. The setting
    `max-blank-lines` allows two.
14. **Members that span lines are set apart.** A blank line separates two consecutive members of a type, its fields,
    methods, constructors, initializers, and nested types, when either spans lines. A member's Javadoc and comments
    belong to it. Put a blank line before a member's line-leading Javadoc, including Markdown documentation and
    documented enum constants, when a sibling precedes it. Keep any leading comments with the documentation. The
    first documented member can follow the opening brace directly. Undocumented enum constants can stay together.
15. **Array brackets belong to the type.** `String[] args`, not `String args[]`. One variable per declaration is
    preferred; when one declaration holds several, they share the type with its brackets. A declaration whose
    variables differ in array dimensions, as in `String[] a, b[]`, is allowed only when configured.
16. **Long literals end with `L`.** A lower-case `l` is easily read as the digit one. Repair never adds a suffix to
    an `int` literal where a `long` is expected: the compiler widens it, the suffix adds characters that small values
    do not need, and code meant to be found by searching for the plain `int` value would no longer match.
17. **No stray semicolons.** A semicolon that ends nothing is removed: an empty statement among the statements of a
    block, or a semicolon among the members of a type or between the declarations of a file. An empty statement that
    is a body, as in `while (next());`, ends its statement and stays.
18. **`package` and `import` lines are exempt from the maximum line length.** They cannot be broken, and are read by
    tools more than by people.
19. **Imports in Google's order.** Static imports go first, followed by a blank line and the other imports when
    both groups are present. Keep imports contiguous and in ASCII order within each group. A blank line separates
    the imports from the first top-level type and its leading comments. Star imports are reported.
20. **A space on both sides of `//`.** A `//` that follows code is preceded by a space, and every `//` is followed
    by one, except in an empty comment, a line of slashes, and the markers tools read without a space, such as
    `//$NON-NLS-1$` and `//noinspection`.
21. **Overloads stay together.** The overloads of a method, and a type's constructors, follow each other; nothing
    else is between them. Otherwise members are in whatever logical order the author chose. `check-overloads`
    controls diagnostics. `reorder-overloads` allows repair to move declarations when grouping is enforced.
22. **Documentation comments.** Documentation aligns with the declaration's first line, including any opening
    annotation. A `/**` comment spans lines: `/**` and `*/` on lines of their own, and each line
    between begins with `*`, one column deeper than `/**`. The content of `<pre>` sections and `{@code}` stays as
    written. Layout repair corrects the margin and lays out prose block tags in compact or expanded form. With
    `javadoc-tags` enabled, existing documentation for a member of any visibility has a
    `@param` tag for each parameter, record component, and type parameter, and a `@throws` tag for each exception its
    `throws` clause names. A missing tag is reported and not repaired, since repair cannot say what a parameter means.
    The [comments and Javadoc design](specs/comments-and-javadoc.md) has the rest.
23. **Operators begin lines.** A line break at a binary operator, at `instanceof`, or at the `?` or `:` of a
    conditional expression goes before the operator, so that the next line begins with it. The line then shows at its
    start that it continues an expression, and an operand added after the last one adds a line without changing the
    last one, the way a trailing comma serves a list (guideline 4). An assignment's `=` is not such an operator: a line
    may end with it.

    ```java
    boolean ready = started              String label = prefix
        && !stopped                          + name
        && queue.isEmpty();                  + suffix;
    ```

    The examples use continuation indentation `1`. Repair moves an operator that ends a line to the start of the next
    one, and joins an operator that stands alone on its line to its right operand. Guideline 5 governs operator
    breaks chosen for long lines.
    When string reflow is enabled, a trailing `+` between aligned, adjacent quoted fragments preserves their
    common left edge. [Quoted fragments](specs/continuations.md#operators)

## Code statistics

Statistics show physical widths and widths subject to the line-length rule separately. They report physical outliers,
the estimated shortest feasible limit from non-exempt code, and a suggested automatic limit. The shared calculation
uses the selected, readable files in a run. [Code statistics design](specs/code-statistics.md)
