# Block layout rules design

Rule group E2, on the [rule engine](rule-engine.md).

## Goal

Check and repair indentation and the lines that blocks open and close on. This covers guidelines 1, 2, 3, 6, and 7 of
the [formatting contract](../formatting-contract.md), the continuation indentation option, blank lines, the Java
guide's vertical separation, and the rule that a `case` starts its line.

## The structure indentation follows

**Containers.** Every line whose first token is code, or a comment followed by code, belongs to a container:
- **The innermost bracket block** holding its first token.
- **A pseudo-block,** a construct without delimiters that holds the token:
  - the statements of a `case`;
  - a body of `if`, `else`, `for`, enhanced `for`, `while`, or `do` that is not a block;
  - the statement of a label;
  - the list of types after `implements`, `extends`, `permits`, or `throws`. It acts as a block whose delimiters take
    no space, so its items are indented one unit from the line of its keyword. The keyword, when it begins a line, is
    indented like the declaration. When the list spans lines, its invisible end marker stands at the start of the line
    after the last type, aligned with the keyword, and the body's `{` continues it there (`type-list-end`, in the
    [continuations design](continuations.md)):

    ```java
    class Parser
    implements
        Closeable,
        Iterable<Token>
    {
    ```

**Units.** In a block, the unit is the outermost element inside the brackets; in a pseudo-block, it is the body. The
brackets decide, not the element that owns the opening marker, because a quirk can give the brackets of an enum
constant's body to an element that does not hold the body's members.

**Reference line.** A container's reference line is the line its content is indented from:
- **A block.** The line that holds its opening marker, as guideline 1 says, in every style. Content nested in a block
  that opens on a continuation line is indented one unit from that continuation line, and its closing marker has that
  line's indentation.
- **A statement's own body, in the traditional styles.** With continuation indentation 1 or 2, the body of a statement
  or declaration is indented from the statement's first line, however far its header wraps:

  ```java
  public static
          void run() {
      go();
  }
  ```

  A header's parentheses cannot wrap that way: their content follows guideline 2's three forms.

  A lambda's body, an anonymous class's body, a switch expression, and an array initializer are not a statement's
  body; they belong to an expression, and follow the line they open on.
- **Pseudo-blocks.** The line of the construct, of `else` for an `else` body, or of the keyword of a type list.

**Continuation indentation is added once.** Traditional styles exist in two variants:
- each further break of a line adds another continuation indentation;
- only the first break adds it, and further breaks of the same statement keep it, while nested content adds its own
  indentation relative to the line it opens on.

Only the second is accepted. The first makes a statement's indentation depend on how many times it was wrapped.

## Kinds of lines

Each line with code is one of these:

| Kind | Rule | Expected indentation |
|---|---|---|
| A unit's first line | `block-indentation` | The first unit of a container: at least the reference line plus one unit; deeper is allowed (guideline 1). Every later unit of the same container: exactly the first one's indentation, so that siblings, such as the elements of one list, line up. The rows of an array initializer are the exception, because numeric alignment indents them differently on purpose, and so are the numbers that `numeric-alignment` or `key-value-pairs` aligns in any list, such as the numbers of an argument list with one on each line, or the numeric keys of `Map.of`: at least the reference line plus one unit, and those rules decide the rest. A label's statement needs only the label's indentation. |
| The value of a key-value list on a line of its own | `block-indentation` | Exactly its key's first line plus one unit, when the list's keys and values are on lines of their own; see the [list rules design](list-rules.md#key-value-lists). When the list's pairs share lines, `key-value-pairs` moves such a value to its key's line, and it is not judged here. |
| A closing marker whose opening marker ends its line | `closing-marker-indentation` | Exactly the reference line's indentation (guideline 2). |
| A continuation of a unit | `continuation-indentation` | Exactly the unit's first line plus the continuation indentation, and at least the container's content when the unit starts on the reference line. A line that starts with `.` is a continuation (guideline 6). In a block other than a body that holds a single unit between markers on lines of their own, such as a condition or a call's only argument, the unit's first line's indentation is expected, and the continuation indentation is accepted too. |
| A structural line of a unit | `continuation-indentation` | Exactly the unit's first line: an opening delimiter of a body on its own line, `else`, `catch`, `finally`, the `while` of `do`, a line that begins with `implements`, `extends`, `permits`, or `throws`, and any line after an annotation of a declaration. These are not continuation lines. |

**Lines not judged here.**
- A line inside a text block or a block comment.
- A blank line, which `blank-line-indentation` judges.
- A closing marker whose opening marker does not end its line.
- A continuation line whose first token starts at the column of a token on the code line above. Guideline 8 allows
  horizontal alignment.

**Comment-only lines.** They move with the code line after them, when they were indented like it.

**Repair.** It computes every target top-down, from the targets of the lines a line depends on. A pass therefore moves
a block's content with its opening line, and each pass makes every line consistent.

## Other rules

- **`indentation-characters` (guideline 7).** With a unit of spaces, indentation holds no tab. With a tab unit, it
  holds tabs, then spaces for alignment only. Repair rewrites it with the same width.
- **`opening-marker-line` (guideline 2).** A block whose content spans lines opens at the end of its line: its opening
  marker is the last code there, so that the content takes one of the guideline's three forms. Several blocks opened
  on one line count as one when they close together, so the marker that opens the innermost of them ends the line,
  as in `run(() -> {`; a text block's opening delimiter counts as such a marker. Repair breaks the line after the
  innermost opening marker, before a block comment that follows it, if any. `if (a\n && b) {` becomes
  `if (\n a\n && b\n) {`.
- **`closing-marker-line` (guideline 2).** When an opening marker ends its line, its closing marker starts a line.
  Repair breaks the line before the marker, at the opening line's indentation. It is not repaired when a comment lies
  before the marker.
- **`case-placement`.** In a `switch` whose braces are on different lines, each `case` starts a line. Repair breaks
  the line before it.
- **`markers-close-together` (guideline 3).** Blocks opened on one line close on one line, and a line closes only
  blocks opened on itself and on at most one other line. Repair follows the guideline's own wording; see
  [Guideline 3](#guideline-3).
- **`blank-line-run`.** No more blank lines follow each other than `max-blank-lines` allows, one by default. Blank
  lines inside comments and text blocks belong to them and are not counted. Repair removes the extra lines.
- **`member-separation`.** A blank line separates two consecutive members of a type, its fields, methods,
  constructors, initializers, and nested types, when either spans lines. A member's comments and Javadoc before it
  belong to it, so a one-line field with a Javadoc spans lines; members that each fit on one line, without comments
  before them, need no blank line between them. A line-leading block or Markdown Javadoc also requires a blank
  line before any subsequent documented sibling, including an enum constant or a documented member after the
  constants. The first member or constant may follow the opening brace directly. Record header components are
  outside the body. Undocumented constants retain the list rules. Repair inserts the blank line before the
  documented member's leading comment group.
- **`blank-line-indentation`.** A blank line is indented as a line of code in its place would be: like the next line
  that is not blank, or one unit deeper when that line begins with a closing marker, since a line in the blank line's
  place would be the block's content. With blank lines configured `EMPTY`, a blank line holds nothing. Indented blank
  lines are the default; empty ones save a few bytes, and some editors then lose the indentation where code is added.
  Lines inside text blocks and comments are left alone.
- **`vertical-separation`.** With continuation indentation 0, a multi-line paragraph, which is a unit with continuation
  lines, is set apart before and after it. The separator is a blank line, or a neighboring line that opens or closes
  its container. A paragraph's leading comment lines belong to it. Repair inserts a blank line. With continuation
  indentation 1 or 2, the rule does not apply, as the contract allows.

## Guideline 3

The guideline says that blocks opened on one line close together on one line, and that when their content does not
allow that, they are not opened on the same line. A line may close only blocks opened on itself and on at most one
other line. `markers-close-together` applies each sentence; the examples show where all the rules together leave
the code, not one rule's step.

**A line closes blocks opened on more than one other line.** The closing markers that belong to the first of those
lines stay. Each later group, of the markers of blocks opened on one line, moves to a line of its own, with the
indentation of the line that opened them. Guideline 2 then ends the outer line with its opening marker, and
guideline 4 gives each element of the outer list a line of its own:

```java
run(a,                    run(
    map(                      a,
        1            →        map(
    ));                           1
                              )
                          );
```

**Blocks opened on one line close on different lines.** When only line breaks and a trailing comma lie between their
closing markers, the comma goes and the markers close together:

```java
run(map(                  run(map(
    1                         1
),                   →    ));
);
```

Otherwise they should not have been opened together, so the line breaks after the opening marker of the outermost
block that does not close with the innermost one, and the inner blocks open on a line of their own:

```java
run(map(                  run(
    1                         map(
),                   →            1
    2                         ),
);                            2
                          );
```

A comment in the way leaves the finding reported and unrepaired.

## Order

The rules run in this order:
1. Line breaks: `indentation-characters`, `case-placement`, `opening-marker-line`, `closing-marker-line`.
2. Indentation: one rule that reports the three indentation rules, then `blank-line-run` and
   `blank-line-indentation`.
3. `vertical-separation`, `member-separation`, then `markers-close-together`.
