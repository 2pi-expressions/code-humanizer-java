# Continuation rules design

Rule group E3, on the [rule engine](rule-engine.md).

## Rules

**`continuation-keyword` (guideline 9).** `else`, `catch`, `finally`, and the `while` that ends a `do` never begin a
line.
- **After a closing brace.** Repair joins the keyword to the brace with one space: `} else {`, `} catch (...) {`,
  `} finally {`, `} while (...);`.
- **After a statement that is not a block.** The finding is not repaired here. The statement is then multi-line, so
  its bodies need braces (guideline 9's consequence). The braces rule of group E6 places the keyword after the
  new closing brace.
- **With a comment between the keyword and what precedes it.** It is not repaired, because joining would move the
  comment.

**`opening-delimiter` (guideline 10).** An opening brace that begins a line is joined to the line of the code that
introduces it, when the configuration avoids such braces for its kind. Two settings decide, each `ALLOWED` or
`AVOIDED`:
- **Bodies:** blocks, the bodies of types and anonymous classes, and the cases of a `switch`;
- **Array initializers.**

`AVOIDED` is the default for both. It is named so, not "forbidden", because some braces can begin a line anyway.

**Braces that keep their line.** No code before them introduces them:
- **A brace that begins an element of a list,** such as a row of a multidimensional array initializer, or an array
  argument of an annotation:

  ```java
  int[][] grid = {
      { 1, 2 },
      { 3, 4 },
  };
  ```

- **A brace that begins a statement or a member:** a block statement, or an instance initializer of a class. Joining
  it to the line before would put two statements or members on one line.
- **A brace after another opening delimiter,** when the two blocks close on the same line.

- **A body's brace after a type list that spans lines,** which `type-list-end` places.

**Not repaired:** a brace with a comment between it and the code before it. Joining would move the comment.

**`type-list-end` (guideline 5).** A type list without delimiters, the types after `implements`, `extends`,
`permits`, or `throws`, acts as a block whose end marker takes no space. When the list spans lines, so that its
keyword is not on the line where its last type ends, the invisible end marker stands at the start of the next line,
aligned with the keyword, and the body's opening brace continues it there, as a brace continues the line of a
closing parenthesis:

```java
class Parser                     void run()
implements                       throws
    Closeable,                       IOException,
    Iterable<Token>                  SQLException
{                                {
```

Without it, the body's first line would have the indentation of the types and nothing would set them apart. This
applies whether opening braces on their own line are allowed or avoided; a list on one line, such as
`implements Closeable, Iterable<Token> {`, keeps its brace. A declaration without a body ends with its `;` after the
last type. Repair breaks the line before the brace, at the keyword's line's indentation.

**Defect found by the stress run.** Before the rule left statements and members alone, it joined an instance
initializer's brace to the field before it, and the one-statement-per-line rule split them again, in a cycle.

## Operators

**`operator-line` (guideline 23).** A binary operator, `instanceof`, or the `?` or `:` of a conditional expression at
a line break begins the line after the break; it does not end the line before it. The line then shows at its start
that it continues an expression, and an operand added after the last one does not change the line before it.
- **Quoted fragments.** With `string-literal-reflow` set to `on` or `auto`, a trailing `+` can join ordinary string fragments on
  adjacent lines when their opening quotes share a column. [Constant string reflow](long-lines.md#constant-string-reflow)
- **The operator** is the code between the left operand's last token and the right operand's first, so that an
  operator written as several tokens, such as `>>`, moves as one.
- **Not operators here:** an assignment's `=` and compound assignments, after which a line may end, as before an
  array initializer; the `&` of a type's bounds, the <code>|</code> of a multi-catch, a lambda's `->`, and the `.` of a
  call chain, which guideline 6 places.
- **What repair writes.** It removes the operator from the end of its line, with the space before it, and puts it and
  one space before the right operand. A comment after the operator stays at the end of the line. An operator that
  stands alone on its line, ending it, has its right operand joined to its line instead; with a comment between
  them, the finding is not repairable.
- **Long lines.** `line-length` prefers the lowest-precedence operator at the current expression level before
  opening delimiters inside its operands. It can keep a literal with the following term of equal precedence when
  they fit together. See the [long lines design](long-lines.md#candidate-breaks).

## Return and assignment parentheses

**`return-parentheses`.** On by default; `return-parentheses: off` turns it off. A `return` expression that continues
on lines of its own is wrapped in parentheses: `return (` ends the statement's first line, the expression's lines follow
one unit deeper, and `);` begins the last line, at the indentation of the line of `return`:

```java
return alpha               return (
&& beta            →           alpha
&& gamma;                      && beta
                               && gamma
                           );
```

- **Lines of its own.** A line of the statement after its first begins with a token of the expression that lies
  outside the blocks inside it, such as `&& beta` or a chain's `.filter(...)`, or the expression begins on the line
  after `return`. Continuation lines are then no longer needed: the parentheses show where the expression ends, and
  the lines read as block content in every continuation style, as braces make a single-statement body a block.
- **Left alone.** A return whose later lines all belong to blocks inside it: a call whose arguments span lines, a
  lambda or an anonymous class with a body, a `switch` expression, or a text block. Their markers hold their lines
  already. A return expression in parentheses already gets no more: its own parentheses are a block, which the block
  layout rules and `line-length` open as they open any other. Parentheses around only part of it, as in
  `return (a) && (b);`, do not hold it, and it is wrapped.
- **Why parentheses are safe here.** They group the whole expression, so they cannot change how it is evaluated.
  Elsewhere repair never adds parentheses (guideline 5).
- **What repair writes.** `(` and a line break after `return`, and a line break and `)` before the semicolon. The
  block layout rules then indent the lines between; in a block that holds a single unit, the unit's lines keep its
  first line's indentation (guideline 2). Comments after `return` stay after the `(`, as in `return ( // why`, when
  the expression begins a later line. A comment before the expression on its first line, or between the expression
  and the semicolon, is in the way, and the finding is not repairable.
- **Long lines.** `line-length` introduces the same parentheses on a line that begins with `return`; see the
  [long lines design](long-lines.md#candidate-breaks).

**`assignment-parentheses`.** On by default; `assignment-parentheses: off` turns it off. The same for an assigned
value that continues on lines of its own: a variable's initializer, of a field or a local variable, and the right side
of an assignment statement, compound ones such as `+=` too. `= (` ends the statement's first line and `);` begins its
last; a value on the line after `=`, as in `MESSAGE =` and a string on the next line, is wrapped as well.
- **Left alone.** An array initializer after `=`, a block of its own that parentheses may not hold; the variables of
  a `for` header and the resources of a `try`; enum constants, whose arguments javac gives an initializer of its own;
  the later variables of a declaration of several, as in `int a = 1, b = 2;`; and assignments inside expressions.
- **Long lines.** `line-length` introduces the same parentheses on a line that begins the declaration or statement
  and holds its `=` and the start of the value.

## Order

These rules run before the block layout rules, in the order `continuation-keyword`, `opening-delimiter`,
`type-list-end`, `operator-line`, `return-parentheses`, and `assignment-parentheses`, so that continuation lines turn
into block content before any rule judges them as continuation lines. A joined or wrapped line is then re-indented in
the next pass by the indentation rule, and the braces rule of E6 runs after them.

## Tests

`OperatorsTest` covers `operator-line`: operators that begin lines accepted; `&&`, `||`, `+`, `>>`, `instanceof`,
`?`, and `:` moved from the end of a line; a comment after the operator kept on its line; an operator alone on its
line joined to its right operand, and reported when a comment is in the way; assignments, type bounds, and
multi-catch left alone; and a return's operators moved as its parentheses wrap it.

`AssignmentParenthesesTest` covers `assignment-parentheses`: on by default, and off; initializers of fields and
variables, assignments, and compound assignments wrapped, also a value that begins after `=`; array initializers,
calls, lambdas, values in parentheses already, enum constants, and `for` headers left alone; and long lines, a call
  breaking its own block, and parentheses around an expression split at an outer operator.

`ReturnsTest` covers `return-parentheses`: on by default, and off; operator and method-chain continuations wrapped; an
expression that begins after `return`; continuation indentation settled inside the parentheses; calls, lambdas,
anonymous classes, and text blocks left alone; a return in parentheses already, whose parentheses open on a long line
and hold its continuation lines without more being added, and one whose parentheses hold only part of it; a comment
  kept after `(`, and one in the way; a body braced first; and long lines split at the outer operator or inside a
  stand-alone call, with a line floor for the parentheses option.

The other rules' tests:

- Each keyword joined to its closing brace.
- A keyword after a non-block statement, and one after an own-line comment, reported without repair.
- `ALLOWED` leaving a <code>{</code> on its own line.
- `AVOIDED` joining the braces of a class, a static initializer, and an array initializer.
- A brace after a type list that spans lines moved to its own line, and left there; a list on one line keeping its
  brace.
