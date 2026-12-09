# Whitespace rules design

Rule group E1; it runs on the [rule engine](rule-engine.md).

## Goal

Check and repair the whitespace between two tokens on the same line. Line breaks, and so indentation, belong to other
rule groups. These rules never add or remove a line break, and never touch whitespace inside comments or literals.

## Sources

- **The contract.** It states one whitespace rule: a comma is followed by a space or ends its line, everywhere
  (guideline 11).
- **Conventional Java spacing.** The other rules follow the spacing that Java's style guides agree on; see the
  [style survey](../status/style-survey.md).
- **Configurable places.** Where projects make different consistent choices, the configuration decides; see
  [Configurable spaces](#configurable-spaces).

## Rules

Each rule looks at two adjacent tokens on the same line and at the trivia between them. "Space" means one or more
spaces or tabs, as the [contract's terms](../formatting-contract.md#terms) define it: a line break, indentation, and
comments are not space. A pair with a comment between them is never reported.

**`whitespace-required`.** A space must separate the two tokens:
- after a `,`, unless a line break or a closing bracket follows;
- after a `;` that ends a statement or a part of a `for` header, unless a closing bracket or `;` follows;
- on both sides of a binary, assignment, or compound assignment operator, of `?` and `:` in a conditional
  expression, of `->` in a lambda or a `case`, of `:` in an enhanced `for` or an `assert`, of `&` between bounds, and
  of `|` between the alternatives of a multi-catch;
- between a keyword and the `(` or <code>{</code> that follows it, as in `if (`, `catch (`, `try {`, and `else {`;
- before the <code>{</code> that opens a body: a block, a type's body, an anonymous class's body, or a `switch`'s
  cases. An array initializer's <code>{</code> is not a body;
- after the <code>}</code> that closes such a body, unless `)`, `;`, `,`, `.`, or `]` follows it;
- after the `...` of a variable-arity parameter: `String... names`;
- at a configurable place that requires one.

**Braces of the same kind.** No space separates two opening braces, or two closing braces, that are next to each other
on one line, whatever they belong to: a double-brace initializer, nested array initializers, or bodies that close
together. This rule comes before every other rule about braces:

```java
List<String> names = new ArrayList<>() {{
    add("a");
}};

int[][] grid = {{ 1, 2 }, { 3, 4 }};

class Inner { void run() { go(); }}
```

**`whitespace-forbidden`.** Nothing but a line break, or nothing at all, may separate the two tokens:
- before a `,`, and before a `;` that ends a statement, unless it follows `(` or `;` in a `for` header or is an empty
  statement;
- between a prefix unary operator and its operand, and between an operand and a postfix operator. A minus before a
  decimal literal is the exception: javac folds it into the literal, so the space after it is part of the literal;
- around `.` and `::`;
- between a method's or constructor's name and its `(`, in declarations and calls, and between the type and the `(`
  of a `new` expression or an annotation's arguments;
- before `[`, except after an annotation, as in `String @A []`;
- before the `...` of a variable-arity parameter, except after an annotation, as in `int @A ... values`;
- between `@` and an annotation's name;
- before the `:` of a label or a `case`;
- at a configurable place that forbids one.

**`line-comment-space`.** A space separates the `//` that begins a comment from code before it on its line, and
from the comment's text after it. An empty comment, a line of slashes, and the markers that tools read without a
space, Eclipse's `//$NON-NLS-1$` and IntelliJ IDEA's `//noinspection`, stay as written. A `///` documentation comment
is not a line comment. Repair rewrites the whole comment token, since an edit may not split a token.

**`trailing-whitespace`.** No spaces or tabs end a line that holds anything else, outside comments and text blocks.
Blank lines have their own rule, `blank-line-indentation`, in the
[block layout design](block-layout.md).

## Configurable spaces

Each place takes `REQUIRED`, `FORBIDDEN`, or `ANY`. `ANY` accepts either, and repair leaves it as it is. A place is
the pair of tokens just inside a pair of brackets, so an empty pair, such as `()` or `{}`, is never judged.

| Place | Example | Default |
|---|---|---|
| Inside the braces of an array initializer | <code>{ 1, 2 }</code> | `REQUIRED` |
| Inside the braces of a body written on one line, a lambda's included | <code>{ run(); }</code> | `REQUIRED` |
| Inside parentheses that hold expressions: arguments of calls and `new`, conditions of `if`, `while`, `do`, `switch`, and `synchronized`, grouping, and the header of a `for` | `run(a, b)` | `FORBIDDEN` |
| Inside parentheses that hold declarations: parameters of methods, constructors, lambdas, and records, a `catch` parameter, and resources | `void run(int a)` | `FORBIDDEN` |
| Inside the parentheses of an annotation's arguments | `@A("x")` | `FORBIDDEN` |
| Inside the parentheses of a cast | `(long) value` | `FORBIDDEN` |
| Inside the angle brackets of type arguments and type parameters | `List<String>` | `FORBIDDEN` |
| Inside brackets that index an array or give a dimension | `values[i]`, `new int[n]` | `FORBIDDEN` |
| After the closing parenthesis of a cast | `(long) value` | `REQUIRED` |

**Why braces differ.** Braces hold blocks and initializers, whose content reads as a unit of its own; parentheses and
brackets hold a part of an expression or a declaration, which reads best close to what surrounds it.

**Another consistent choice.** hibernate-core writes spaces just inside parentheses that hold expressions, and none
inside parentheses that hold declarations, types, or annotation arguments. The separate settings for expression and
declaration parentheses let a project keep that choice.

## Repair

- A missing space is repaired by inserting one space after the first token.
- Forbidden whitespace is repaired by deleting it.
- Trailing whitespace is repaired by deleting it.

Each repair touches only the whitespace between two tokens, so it never changes the program.

**Configured places come first.** The rules for commas and semicolons step aside before a closing bracket, so that the
configured place decides the space just inside it. Without that, a forbidden space before `}` and the space after a
`;` repaired each other in a cycle.

## Tests

- One accepted and one rejected example for each case above, and a repair test for each rule.
- Comments between tokens are left alone.
- Each configurable place: required, forbidden, and accepted either way. Spaces after a cast, and around `...`.
- Spaces around `//`, and the comments left as written.
