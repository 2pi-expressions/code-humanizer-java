# Declarations and files design

Rule group E6, on the [rule engine](rule-engine.md). It covers guideline 12, braces for
multi-line bodies, annotations spread across lines, and rules about declarations and file contents.

## Rules

| Rule | Repaired |
|---|---|
| `modifier-order` | yes |
| `annotation-line` | yes |
| `multiline-body-braces` | yes, for the shapes below |
| `single-declaration` | when configured |
| `array-type-style` | yes |
| `import-order` | yes, unless a comment lies among the imports |
| `overloads-together` | when configured |
| `long-suffix` | yes |
| `stray-semicolon` | yes |
| `final-newline` | yes, when forced or prohibited |
| `top-level-type-name` | no |
| `star-import` | no |
| `empty-block` | no |
| `literal-control-character` | no |

### `modifier-order` (guideline 12)

**The rule.** Each contiguous run of modifiers follows the merged order of the Java Language Specification's
modifier productions:

```text
public protected private abstract default static final sealed non-sealed transient volatile synchronized native strictfp
```

A module's `requires` takes `transitive` before `static`.

**Runs.** An annotation between modifiers ends a run, so `static @Deprecated public` is two runs, each in order. A
type annotation next to its type, as in `public static @Nullable String name()`, therefore stays there.

**Repair.**
- It swaps the modifiers' words and keeps the whitespace between them.
- It does not repair a run that holds a comment, or a modifier spelled with Unicode escapes.

**Safety.** javac keeps modifiers as a set, so invariant I6, which compares `getFlags()`, an `EnumSet`, is not
affected by the order.

### `annotation-line`

An annotation spread across lines shares neither its first line with code before it, such as other annotations, nor
its last line with code after it. Comments may share them.

```java
@Deprecated @Table(                   @Deprecated
    name = "orders"           →       @Table(
) class Order {                           name = "orders"
                                      )
                                      class Order {
```

- **Which annotations.** Declaration annotations and type annotations. An annotation that is the value of another
  annotation's argument is an element of that list, so guideline 4 places it instead.
- **Repair.** It breaks the line before the annotation and after it, at the indentation of its first line.
- **With long lines.** An annotation's arguments are spread only when the annotation alone does not fit: a long line
  first moves a declaration's annotations to the lines before it. See the
  [long lines design](long-lines.md).

### `multiline-body-braces`

**The rule.** A body of `if`, `else`, `for`, enhanced `for`, `while`, or `do` that is not a block and not an empty
statement must be a block when its statement spans lines. An `if` directly following `else` is not a body for this
rule. A statement spans lines when:
- **`if` and `else`:** the whole `if` statement spans more than one line;
- **`for`, enhanced `for`, and `while`:** the body ends on a later line than the closing `)` of the header;
- **`do`:** the body ends on a later line than `do`.

The finding is reported at the first line and column of the body.

**Repair.** It braces the body, setting whitespace explicitly and changing nothing else.

```java
if (ready)                  if (ready) {
    start();         →          start();
else                        } else {
    wait(1);                    wait(1);
                            }
```

- **Repairable shape.** The body starts on a later line than its header.
- **Opening brace.** ` {` goes right after the header's `)`, or after `else` or `do`, before any trailing comment on
  that line.
- **Closing brace.** It goes on a new line after the body's last line, after any trailing comment there. The new line
  copies the exact leading whitespace of the line holding the statement's keyword, and the line ending of the body's
  last line. The body's own lines are not changed.
- **Continuation keywords (guideline 9).** When the `if` branch is braced and an `else` follows, the `else` is placed
  as `} else` on the line after the branch's last line, with the indentation of the `if` line. The `while` that ends a
  `do` is placed the same way: `} while (...);`. An `else if` becomes `} else if (...) {`, and the inner `if` is
  checked as its own statement. A `}` followed by a line that begins with `else` is joined by `continuation-keyword`.

**Not repairable.** These findings are reported and left alone:
- the body starts on its header's line, as in `if (a) foo(` followed by `b);` on the next line;
- a comment on a line of its own lies between the end of the `if` branch and `else`, or between the body of a `do` and
  its `while`;
- code follows the body on its last line;
- a comment trails the body's last line, but the statement is neither followed by `else` or `while` nor directly in a
  block. The comment then belongs to an element outside the statement.

**Line length.** Bracing can lengthen a header line by two characters; the long-line rule then deals with it. When a
long line holds a single-statement body that ends the line, the long-line rule braces that body first, so that it
never leaves a multi-line statement whose body cannot be braced.

### `single-declaration`

**The rule.** A declaration declares one variable: `int a, b;` is reported at `b`. Fields, locals, and `for`
initializers count; parameters do not. javac gives each variable of such a declaration its own tree, sharing one
modifiers tree, which is how they are recognized.

**Repair, when configured.** With declarations split, each further variable gets a declaration of its own, with a
copy of the text of the modifiers, annotations, and type, so its meaning is unchanged:

```java
private static int a = 1, b[] = {};   →   private static int a = 1;
                                          private static int b[] = {};
```

End-of-line comments decide what can be split:
- **A comment between two variables** stays with the variable before it:

  ```java
  long c, // first        →   long c; // first
      d; // second            long d; // second
  ```

- **A declaration on one line followed by a comment on that line** is reported and not split. The comment may describe
  all its variables or only the last, and splitting would attach it to one.
- **A comment inside the copied text** blocks the split, because copying it would duplicate its words.
- **A `for` initializer** is never split.

A documentation comment before the declaration, a <code>/** */</code> comment or a run of `///` lines, documents
every variable of the declaration; javac's documentation tool shows it for each. Each new declaration therefore gets
a copy, so that no variable loses its documentation:

```java
/** The limits. */                          →   /** The limits. */
public static final int LOW = 1, HIGH = 9;      public static final int LOW = 1;
                                                /** The limits. */
                                                public static final int HIGH = 9;
```

An ordinary comment before the declaration documents nothing and stays where it is.

### `array-type-style`

Array brackets belong to the type: `String[] args`, not `String args[]`. One variable per declaration is preferred;
when a declaration holds several, the brackets that all of them share belong to the type: `int a[], b[]` becomes
`int[] a, b`. A declaration whose variables differ in dimensions, such as `String[] a, b[]`, is reported unless
`mixed-array-declarations` allows it, which is advised against; repair splits it into declarations of their own, and
each then gets its brackets moved. Parameters, `catch` parameters, lambda parameters, and the variables of a `for`
header follow the same bracket placement rule. A mixed-dimension `for` initializer is reported and preserved because
its variables must remain in one declaration. Matching brackets in a `for` initializer can move to the shared type.
Repair leaves the brackets in place when moving them might change which array level a type
annotation applies to, or when a comment separates the brackets from the name or from each other. It reports the
remaining bracket placement. Java places the dimensions after the declarator before the dimensions written with the
type when it constructs the array type. [Java Language Specification, Array Variables](https://docs.oracle.com/javase/specs/jls/se25/html/jls-10.html#jls-10.2)

### `import-order`

Imports follow the order of Google's Java style:
- all static imports in one block, then all other imports in another;
- one blank line between the two blocks when both exist, and no other blank line among the imports;
- within each block, the imported names in ASCII order.

Repair rewrites the imports in that order, each as written. When the first import shares a line with the end of a
multiline comment, later import lines start at the top-level margin. When a comment, or anything other than imports, lies
among them, the finding is reported and not repaired, since a comment's place among imports may mean something. A
file with module imports is not judged, since the style does not place them. Invariant I6 compares imports as a set,
so reordering them does not count as a change of the program.

### `import-separation`

A blank line separates the final import from the first top-level type and any documentation, comments, or annotations
that lead it. Repair inserts that line at the boundary and keeps trailing import comments attached to the import.
An existing blank line satisfies the rule. This check applies independently of import ordering.

### `overloads-together`

The overloads of a method, methods of one name in one type, follow each other, and so do a type's constructors:
nothing else is between them. Members are otherwise in whatever logical order the author chose. Repair moves an
overload that is apart from the others to follow the last overload before it, with its comments and annotations, only
when `reorder-overloads` is on; it is off by default, because moving code is a larger change than the other repairs,
and a person may prefer to move the others instead. Invariant I6 compares a type's methods and constructors as a set.

### Literals, semicolons, and the end of the file

- **`long-suffix`.** A long literal ends with `L`, never `l`, which looks like the digit one. Repair changes the case
  of the suffix only. It never adds a suffix to an `int` literal where a `long` is expected: the compiler widens it,
  small values do not need the characters, and code meant to be found by searching for the plain `int` value would no
  longer match. No formatter surveyed adds one either.
- **`stray-semicolon`.** A semicolon that ends nothing is removed: an empty statement among the statements of a block
  or a `case`, and a semicolon among the members of a type or between the declarations of a file. An empty statement
  that is a body, as in `while (next());`, ends its statement and stays. A line that holds only stray semicolons is
  removed whole.
- **`final-newline`.** The file ends with a line terminator when `final-newline` is `forced`, and without one when it
  is `prohibited`; `allowed`, the default, accepts either.

### Rules repair leaves to people

| Rule | What is reported | Why it is not repaired |
|---|---|---|
| `top-level-type-name` | A top-level type not named after its file, when the file name is a Java identifier's. Classes, interfaces, enums, records, and annotation types count. | The type belongs in a file of its own. |
| `star-import` | An import ending in `.*`, static or not. | Repair would need the class path to know which names the star brings in. |
| `empty-block` | A block with nothing between its braces, not even a comment. | Only the author can write the comment that says why it is empty. |
| `literal-control-character` | A string or character literal that holds a control character written as itself, such as a tab. Text blocks are exempt. | Respelling a literal changes its source spelling, which invariant I6 compares. |

**Exemptions from `empty-block`.** Empty method bodies and empty constructor bodies each have a setting,
`empty-method-bodies` and `empty-constructor-bodies`, `allowed` by default or `commented`. Lambdas, initializers,
`catch` blocks, and statement blocks always need the comment. An empty private constructor of a class with static
members only is common; this repository writes the reason in it, as in `// Static members only.`

## Order in the standard rules

The standard pipeline applies whitespace, continuations, operator placement, expression parentheses, block layout,
statement braces, lists, line length, declarations, contents, and Javadoc, in that order. Statement braces are
placed before list layout and line-length repair. List placement can resolve an overflow before line-length
repair sees it. Within the Javadoc rules, form and comment shape precede block-tag layout.
[Rule-order tests](../harness-guide.md#testing-rule-order)

## Tests

- **`DeclarationsTest`:**
  - modifier order and its whitespace;
  - annotations ending a run;
  - a run with a comment;
  - `requires`;
  - further variables, including brackets after a later name;
  - splitting declarations, with each kind of end-of-line comment;
  - annotations spread across lines, and an annotation that is another's value;
  - type names;
  - star imports and import order;
  - array brackets, and mixed dimensions with and without the setting;
  - overloads, reported and moved when allowed.
- **`BracesTest`:**
  - the bodies of a multi-line `if`;
  - one-line statements;
  - a trailing comment;
  - a body on its header's line;
  - a continuation keyword after the new brace.
- **`ContentsTest`:**
  - empty blocks, and the settings for method and constructor bodies;
  - control characters;
  - long suffixes;
  - stray semicolons, a line of them included;
  - the final newline, forced and prohibited.
