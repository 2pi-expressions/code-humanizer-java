# Long lines design

Rule group E5 implements guideline 5 of the [formatting contract](../formatting-contract.md). It uses parsed blocks
and expressions to choose where a long line breaks.

## Rule

**`line-length`.** A line is no longer than the maximum line length. Tabs count to the next multiple of the
configured tab width.

**Reported, never repaired:** a line of a text block after its first, whose content repair may not change.

**Comment lines:** a line that holds only a comment, or that lies inside a block comment such as Javadoc, is
rewrapped between words when `comment-reflow` allows it and the comment's text is prose; otherwise its finding says
why the text stays as written. The [comment reflow design](comment-reflow.md) describes both.

**Repaired:** other long lines. Repair takes one candidate break per pass. The engine then re-reads the source, and
the other rules settle the result: indentation, closing markers, and one element per line.

Width estimates for a continued block can inspect later lines recursively. The analysis reuses line-width estimates
for the same layout and comment treatment. A new repair pass builds a fresh analysis for the new text.

## Candidate breaks

The order is the contract's.

After trying to move a trailing comment, the rule can reflow an overlong constant string when the setting below
is enabled. When that candidate is unavailable, it proceeds with the structural breaks.

**Phase A, blocks and expressions.** A block is a pair of `()`, `[]`, `{}`, or `<>`. The candidates are:
- **A block that opens and closes on the long line.** It has content and no comment just inside its markers.
- **A block that opens on the long line and closes on a later one.** It is a candidate when code follows its opening
  marker on the line. Examples are generated code's `void m() { int a;` and a try-with-resources whose resources span
  lines. Repair breaks after the opening marker only, and the closing-marker rule moves the closing marker.
  - **Its later lines.** Opening the block moves its first element one unit deeper, with that element's continuation
    lines. The block is a candidate only when those later lines, one unit deeper, still fit or can be made to fit.
- **An introduced block.** This is the body of an `if`, `else`, `for`, or `while` that is a single statement ending
  its header's line. Repair braces it:

  ```java
  if (isReady()) {
      run(alphabet, beta); // go
  }
  ```

  Without this, opening a block inside the statement made it multi-line, and the braces rule then reported its body as
  not repairable.
- **Return and assignment parentheses.** With `return-parentheses` or `assignment-parentheses` on, the default:
  parentheses around the expression of a `return`, or the value of a declaration or assignment, on a line that begins
  the statement and holds `return` or the `=` and the start of the expression, whatever the expression, unless it is
  in parentheses already or a comment lies between it and its anchor or its semicolon. They serve as a braced body
  does. Repair writes `return (` or `= (`, the expression one unit deeper, and `);`, as the rules of the
  [continuation rules design](continuations.md#return-and-assignment-parentheses) do:

  ```java
  return alphabetical && betamaximum && gamma;      →      return (
                                                               alphabetical && betamaximum && gamma
                                                           );
  ```

- **Operator expressions.** Consider binary operators, `instanceof`, and the `?` and `:` of a conditional
  expression. Operators inside blocks opening on the line become eligible after those blocks open. At the current
  level choose the lowest-precedence operator. Among equals choose the last one that leaves the preceding line
  within the limit, or the first if none does. A conditional breaks before both `?` and `:`. The new line begins
  with the operator at the continuation indentation, or at the unit's own indentation inside a block that holds
  that unit alone, such as a condition or parenthesized return expression.
  - **Literals followed by another term.** Move the break before a literal when it is an operand followed by
    another binary operator of equal precedence in the same chain and both terms fit together on the new line.
    Include the leading operator and the new indentation in that measurement. Keep any comments adjacent to the
    literal in place. A leading literal can stay with the next term when the whole expression fits after adding
    return or assignment parentheses. Apply this preference only while repairing a long line. See the
    [checked `qualified` sample](../../samples/expected/return-parentheses/Returns.java).
  - **Operands of a lower operator.** When the operator the line would break before has an operator of lower
    precedence above it in the expression, on another line already, the line is part of that operator's operand.
    It does not continue at operators that the lines around it do not share: the operand is wrapped in parentheses,
    `(` ending the line it opens on, one unit deeper inside, and `)` beginning a line at that line's indentation, and
    it breaks inside them as a block of its own. The parentheses group what the precedence groups already, so they
    cannot change how the expression is evaluated. An operand that begins on an earlier line is not wrapped.

  The precedence is the Java Language
  Specification's, from the lowest: `?:`, <code>||</code>, `&&`, <code>|</code>, `^`, `&`, `==` and `!=`, the
  relational operators and `instanceof`, the shifts, `+` and `-`, and `*`, `/`, and `%`.

**Precedence.** Enclosing blocks open before their contents. A block outside the expression follows the usual
rightmost-first order. Prefer the lowest-precedence operator over a block inside an operand of that expression.
An operand that still exceeds the limit can then open its own blocks.
If the added indentation would make the operator layout exceed the limit and opening an existing block can fit,
open that block.
- **Continued blocks.** A block that continues past the line holds everything after its opening marker, so it comes
  before the blocks inside it.
- **Braced bodies.** A braced body ends the line, so it comes before the blocks to its left, and before those inside
  it.
- **Return and assignment parentheses.** If enabled and available, add them in the same repair as the operator
  break and measure the split at the expression's new indentation. When there is no eligible operator, an
  expression such as a stand-alone call opens its own block if that can make the line fit. Whole-expression
  parentheses are still available when the call's blocks alone cannot make it fit.
- **Compact form.** When the block's content fits on one line at one more indentation unit, it all goes on that
  line:

  ```java
  CharBuffer newBuffer = CharBuffer.allocate(
      Math.max(byteBuffer.remaining() + toAppend, byteBuffer.capacity() / 2)
  );
  ```

- **Expanded form.** Otherwise the block takes one element per line: a break after the opening marker, after each
  comma of the block's list, and before the closing marker. A comment after a comma stays on the earlier line, and the
  break follows it. `list-element-line` breaks the same way. A key-value list, such as the arguments of `Map.of`, does
  not break after a key's comma: each pair takes a line, and `key-value-pairs` then aligns the values, or puts keys and
  values on lines of their own when the pairs do not fit; see the [list rules design](list-rules.md#key-value-lists).
- **Closing markers after the block.** Some closing markers can follow the opened block's on its line, for blocks
  opened on earlier lines. Guideline 3 forbids them to share the new closing line. Each group of them, closing blocks
  opened on one line, gets a line of its own at that line's indentation:

  ```java
  go(ready,                                    go(
      run(alphabet, betamax, gamma));    →         ready,
                                                   run(
                                                       alphabet, betamax, gamma
                                                   )
                                               );
  ```

  The example shows where all the rules leave the code, not this rule's step alone. This rule opens `run(`, in the
  compact form, and gives `go`'s closing marker a line of its own. Guideline 2 then ends `go`'s first line with its
  opening marker, and guideline 4 gives `ready` a line of its own, since `go`'s elements span lines; see the
  [list rules design](list-rules.md).

**Annotations before their arguments.** A declaration's annotations move to the lines before it before any of their
arguments are spread: when every candidate block on the line lies in the declaration's leading annotations, the line
breaks after those annotations first. An annotation's arguments are spread only when the annotation alone does not
fit, and an annotation spread across lines then has its first and last lines to itself (`annotation-line`, in the
[declarations design](declarations-and-files.md)). This puts the contract's "annotations" case ahead
of its numbered example, where the annotations' own blocks (`A6` to `A8`) came before the break after them (`B3`).

**Phase B, spans.** These apply when no block is left, also right to left:
- before a keyword that announces a span of a declaration: `implements`, `extends`, `permits`, or `throws`;
- after the last of a declaration's leading annotations, when the declaration continues on the line;
- inside a type list that begins its line with its keyword: the compact form puts all its types on the next line, one
  unit deeper, and the expanded form one type per line, when they do not fit on one:

  ```java
  class Parser                              class Parser
  implements Closeable, Iterable<Token> {   implements
                                       →        Closeable,
                                                Iterable<Token> {
  ```

**Not candidates.** No break is placed before `,`, `<`, `(`, or `[`. No break is placed where a comment lies in the
way.

## Constant string reflow

The default `string-literal-reflow=auto` permits `line-length` to rebuild ordinary quoted strings and supported
constant concatenations that look like prose and contribute to an overflow. The rule reads javac's decoded
literal values and evaluates literal addition with Java's grouping, numeric promotion, and overflow.
Parentheses, ordinary string, character, number and boolean literals, and `+` form the supported constant
subset. Text blocks keep their original spelling, including opening quotes written with Unicode escapes.
Comments inside a run protect that span from reflow.

Automatic classification uses the recomposed value, even when a query keyword, escape, template delimiter,
or URL crosses a Java literal boundary. The trained score combines Unicode words, sentence capitalization,
punctuation and English function words with signals for identifiers, operators, queries, shell commands,
templates, utility CSS, escapes, and URLs. Clear syntax or varying indentation across nonblank decoded
rows preserves a mixed prose-and-code expression. A concatenation containing a run-time operand keeps its
literal fragments in automatic mode. Independent expressions such as call arguments can still reflow.
Other rules can wrap the surrounding Java syntax in each of these cases.

Choose `on` to reflow any supported constant expression and `off` to preserve literal spellings. Aligned
quotes already in the source may keep a trailing `+` in either enabled mode. The classifier favors keeping
ambiguous text, including strings with few word boundaries.
[Training examples, model, and held-out results](string-reflow/README.md)

Explicit formatting repacks supported concatenations that already span source lines, even when they fit
within the width. It also tries string reflow before general width breaks for an overlong concatenation.
A chain that begins on its own line can reuse that quote column when continuation indentation permits it.
Otherwise, a parenthesized group lets the quotes align inside it. Ordinary repair uses reflow for diagnosed
overflows. [Formatting fixture](../../samples/format/expected/ExplanationFragments.java) ·
[Fixture with continuation indentation](../../samples/format/expected/continued/ExplanationFragments.java)

The rule keeps the complete string value, including each space, tab, and line terminator. It starts a new
quoted fragment after each embedded CR, LF or CRLF, including when Java escapes or character literals spell
those characters. It then breaks an overlong fragment before horizontal spaces or tabs where possible, and
otherwise at a word or symbol boundary. An intra-word hyphen can end a fragment. A bullet and the text it
introduces stay together. Breaks preserve grapheme boundaries, and an unbreakable fragment can leave a
line-length finding. A URL stays together when another viable break is available. A URL too wide for its own
line can use the usual word and symbol breaks within its span. These choices adapt Unicode line-breaking practice to source strings, where whitespace
must be retained in the value. [Unicode Line Breaking Algorithm](https://www.unicode.org/reports/tr14/)

For a multiline result, all quoted fragments begin at the same column and `+` ends each line that joins the
next fragment. Reusing an unparenthesized addition keeps its precedence. When opening a new group, the rule
uses parentheses so a surrounding operator, call, or receiver still sees the same constant expression. It preserves the file's character encoding and uses the local
physical line terminator. A candidate can only replace its entire source span when the current repair scope
allows it. [Java string literals and escape sequences](https://docs.oracle.com/javase/specs/jls/se25/html/jls-3.html#jls-3.10.5) ·
[String concatenation and constant expressions](https://docs.oracle.com/javase/specs/jls/se25/html/jls-15.html#jls-15.18.1)

The checked sample compares exact output and diagnostics and requires a stable second pass. The engine test
compiles both versions with javac and compares their values and constant string identity. The corpus repair profile compares literal spellings and parse-tree shape with reflow disabled. Corpus stress
uses the default automatic mode.
[Source, settings, and expected output](../../samples/expected/string-literal-reflow/)

### Text block reflow

`string-literal-text-blocks` defaults to `off`. Set it to `on` to prefer a new text block for an eligible
ordinary string expression at Java source level 15 or later. The recomposed value must end in LF. Reflow
keeps its existing rows and places the closing delimiter on its own line. Explicit formatting can convert
a concatenation whose source already fits on one line. Reflow uses ordinary quoted strings
when a row or delimiter would exceed the width or when the combination cannot be spelled without losing
whitespace. Existing text blocks retain their contents and line breaks.

The generated rows and closing delimiter share one extra indentation unit to give javac the exact margin
to strip. Leading content indentation remains part of the value, and escapes preserve meaningful trailing
spaces, tabs, backslashes and carriage returns. Physical source line endings follow the file. Javac decodes
each physical break as LF, so reflow keeps any carriage return in the original value as an explicit `\r` escape.
[Java Language Specification on text blocks](https://docs.oracle.com/javase/specs/jls/se25/html/jls-3.html#jls-3.10.6) ·
[Source fixture](../../samples/format/input/TextBlockReflow.java) ·
[Expected text blocks](../../samples/format/expected/TextBlockReflow.java)

## Comments that make a line too long

When a line's code fits the limit and the comments that end it do not, the comments move to a line of their own
before the line, instead of a block being opened for them:

```java
go(); // a remark that makes the line too long      // a remark that makes the line too long
                                               →    go();
```

The move applies when the line's code fits without the comments, the comments fit on a line of their own where they
go, and they are line comments or one-line block comments, not a documentation comment. They never leave the block
they are in:
- **After an opening marker that ends the line,** as in `run(() -> { // why`, they belong to the block it opens and
  become its first line.
- **Otherwise** they belong to the unit of their block that the line's code ends: the statement, member, or list
  element. They move before that unit's first line, which may be lines above, as for a comment after `});`:

  ```java
  run(() -> {                                     // a remark after the closers
      work();                               →    run(() -> {
  }); // a remark after the closers                    work();
                                                  });
  ```

- **When that unit does not begin its line,** the line is split first: after the opening marker of the block that
  begins earlier on the line and does not close with the unit, or else before the unit. A later pass moves the
  comments.

A blank line goes before the moved comments, so that they read as a heading of the line rather than as a remark on
the code above, unless the line before is blank, holds only a comment, or ends with the opening marker of a block,
`->`, or `:`. Otherwise the line's blocks are candidates as usual, and a comment may end up at the end of a shorter
line, where it stays.

## Lines exempt from the limit

These lines cannot be shortened without changing their content, and are not reported at all:
- `package` and `import` lines, which are never wrapped;
- lines of text blocks;
- comment lines of a `<pre>` section or a Markdown code fence;
- comment lines whose text begins with `$ `, a shell command meant to be copied;
- comment lines whose longest unbreakable unit, a word or a tag with its first argument such as a long URL, is over
  the limit.

They are the lines whose floor, in the [code statistics design](code-statistics.md), is over the limit.

## Not candidates

No break is placed before `,`, `<`, `(`, or `[`, nor after a lambda's `->`: the lambda's body is a block, or an
expression whose own blocks are candidates.

## Lines that cannot be made to fit

Before repairing, the rule checks whether breaking every candidate would make every resulting line fit. Each of
those lines is indented one unit per open block. The lines after a span keyword also get the continuation
indentation.

When the lines would not fit, the finding says so. The configuration then decides:
- `unchanged`, the default, reports the line and leaves it as it is;
- `improve` applies the candidate breaks anyway and still reports what remains;
- `extreme` acts as `improve` until it has behavior of its own.

## Interaction with the other rules

- **Lists.** A list counts as wrapped only when a line break lies between two of its elements. The compact form,
  with all elements on one indented line, is therefore accepted by `list-element-line` and `key-value-pairs`.
- **Closing markers.** Both forms leave the closing marker at the start of its own line. The closing-marker rule
  (guideline 2) needs that, because the opening marker ends its line.

## Decisions

- **Operator precedence shows what belongs together.** Repair separates the largest parts of the expression before
  splitting a call, index, or group inside one operand. A short literal such as a concatenation separator reads with
  the term that follows it when they share a line.
- **Floors count optional breaks.** The floor of a line compares layouts with and without introduced parentheses
  and operator breaks. An operator break may leave the operand blocks intact. Breaking can make a line deeper as
  well as shorter.
- **No parentheses are introduced, except around a whole return expression or assigned value, and around an operand
  that breaks inside a lower operator's operation.** Bracing a statement's body is the
  introduced block that repair uses. Parentheses are not added to break a line, such as around a long string
  concatenation or a condition of `||` operands inside an expression: parentheses group an expression, and adding
  them can change how it is read and evaluated, not only how it is laid out. Such a line falls back to whatever block
  it holds, or is reported. Parentheses around the whole expression of a `return` group nothing that was not grouped
  already, so with `return-parentheses` on they are a candidate too.

## Tests

`LongLinesTest` covers:
- the compact and expanded forms;
- the expanded form of a key-value list, one pair per line (`KeyValuePairsTest`);
- span keywords;
- the annotation run;
- annotations moved to the line before before their arguments are spread;
- a type list in the compact and the expanded form;
- an unfittable line left unchanged, and improved when asked;
- a braced single-statement body, and a block that holds the whole statement opened first;
- a block that continues on later lines, opened before the blocks inside it;
- return parentheses with operator breaks, stand-alone calls opening their argument lists, and the fallback when
  the operator break would indent an argument past the limit (`ReturnsTest`);
- lowest-precedence operator breaks, the last fitting equal-precedence break, both parts of a conditional,
  literal packing with width and comment boundaries, and the measured operator floor (`OperatorBreaksTest`);
- an inline comment kept with the element before it;
- the closing markers of earlier lines given a line of their own;
- settling together with every standard rule.
