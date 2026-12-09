# List rules design

Rule group E4, on the [rule engine](rule-engine.md).

## Lists

A list is a run of elements separated at the list's own level, after an opener. Java has these:

| List | Opener | Separator | Handled by |
|---|---|---|---|
| Arguments of a call or `new`, and of an explicit constructor call | `(` | `,` | `list-element-line` |
| Arguments of a map factory such as `Map.of`, alternating keys and values | `(` | `,` | `key-value-pairs` |
| The last arguments of any call, or elements of any array initializer, that alternate literal keys and values | `(` or <code>{</code> | `,` | `key-value-pairs`, the elements before them `list-element-line` |
| Parameters of a method, constructor, or lambda | `(` | `,` | `list-element-line` |
| Components of a record header | `(` | `,` | `list-element-line` |
| Arguments of an annotation | `(` | `,` | `list-element-line` |
| Elements of an array initializer, also as an annotation's value | <code>{</code> | `,` | `list-element-line`, `numeric-alignment`, `trailing-comma` |
| Type arguments and type parameters | `<` | `,` | `list-element-line` |
| Resources of a `try` | `(` | `;` | `list-element-line` |
| Enum constants | the enum's <code>{</code> | `,` | `list-element-line`, `trailing-comma` |
| Types after `implements`, `extends`, `permits`, or `throws` | the keyword | `,` | `list-element-line`, and long lines (guideline 5) |
| Variables of one declaration, `int a, b;` | the type | `,` | `single-declaration` |
| Statements, members, and imports of a container | the body or the file | none | `statement-per-line` |
| Parts of a `for` header | `(` | `;` | not judged |
| Alternatives of a multi-catch, `A \| B` | none | <code>\|</code> | not judged |
| Bounds of a type parameter, `A & B` | `extends` | `&` | not judged |
| Labels of a `case`, `case A, B` | `case` | `,` | not judged |
| Modules after `to` and services after `with` in `module-info.java` | the keyword | `,` | not judged |

The lists not judged are short in practice; each is a candidate for a later rule.

**Different handling.**
- **The type lists after a keyword** act as blocks whose delimiters take no space. Their items are indented one unit
  from the keyword's line (a pseudo-block of the [block layout design](block-layout.md)), and long
  lines break them in the compact or the expanded form.
- **Enum constants** end at the enum's `;`, or at its <code>}</code> when no member follows.
- **Resources** may end with a `;` before the `)`, which is not a separator. Likewise, a trailing comma before an array
  initializer's <code>}</code> separates nothing and belongs to no element.

**Spanning lines.** A list's elements span lines when the first element starts on another line than the last
element ends (guideline 4). All elements on one line after a break that follows the opener, the compact form of
guideline 5, do not span lines.

**Packed lists.** A list is packed when all of these hold:
- it has at least six elements;
- each element is a single token, or a minus and a literal;
- at least one line holds two elements or more.

A key-value list is never packed.

### Key-value lists

The arguments of a call to a map factory alternate keys and values, so its elements come in pairs. A list is a
key-value list by its method or its literal keys. **By its method**, when it has an even number of arguments, at least two, and
the call names one of these factories:
- the JDK's `Map.of`;
- Guava's `of` of `ImmutableMap`, `ImmutableSortedMap`, `ImmutableBiMap`, `ImmutableMultimap`,
  `ImmutableListMultimap`, and `ImmutableSetMultimap`;
- Vavr's `of` of `HashMap`, `LinkedHashMap`, and `TreeMap`;
- Eclipse Collections' `of` and `with` of `Maps.immutable`, `Maps.mutable`, and `Maps.fixedSize`, and
  `UnifiedMap.newWithKeysValues`.

The names are matched as written, not by resolving types, so `java.util.Map.of` and `ImmutableMap.<K, V>of` match,
and a static import of `of` does not. `Map.ofEntries` takes a plain list of entries, each a pair already, and
`list-element-line` judges it.

Projects may also supply exact, case-sensitive selectors with `key-value-methods`. For example, configure
`log.with,LOG.with` when those are the names used for a logger API that takes alternating keys and values.
The selector is a dotted Java name such as `log.with`, or a bare method name for an unqualified call. Use a
receiver name specific to the API to avoid matching other calls. Selectors match source names and do not resolve
types or follow expressions such as `getLogger().with(...)`.

**By its literal keys**, when the list holds the arguments of any call or constructor, or the elements of an array
initializer, and at least two pairs end it, counted from the end, each of which:
- has a key that is a literal of the same type as the other keys: a number, possibly negative, a character, or a
  string, but not a `boolean`, whose two values make flags far more often than keys;
- has a key that no later pair has, since a map holds each key once;
- has a value that is not a literal like its key: not a number after a number key, and not a string or `null` after a
  string key.

The pairs are those that meet all three; the first pair, counted from the end, that does not ends them. The elements
before the pairs are laid out as in any list, by `list-element-line`, one per line when the list spans lines:

```java
String line = format(
    template,
    "name",  name,
    "count", count
);
```

The conditions keep plain lists plain: `List.of("a", "b", "c", "d")` and `{1, 2.5, 3, 4.5}`, whose values are like
their keys; `arraycopy(source, 0, target, 0, length)`, whose zeros repeat; and a call's `boolean` flags. A call whose
last arguments happen to alternate literals and other values, as `handle(type, "a.b.Type", registry, "type",
name)` does, is still taken for one; nothing in its syntax says otherwise.

## Rules

**`list-element-line` (guideline 4).** When a list's elements span lines, and the list is not packed:
- **Each element starts its own line,** the first one too, after the opener. Repair breaks the line before the
  element, at the opener line's indentation plus one unit. The indentation rule then settles it.
- **Each separator ends its line.** A comma that begins a line is moved to the end of the line before it.
- **A comment in the way.** A comment between a separator and the next element stays on the earlier line, and the
  break follows it. A comma that begins a line is not moved when a comment lies before it.

**No mixed forms in one list.** A call does not put one element on its opening line and spread another across lines.
Each of these is accepted, when the lines fit:

```java
go(ready, run(alphabet, betamax, gamma));

go(
    ready, run(alphabet, betamax, gamma)
);

go(
    ready,
    run(
        alphabet, betamax, gamma
    )
);

go(
    ready,
    run(
        alphabet,
        betamax,
        gamma
    )
);
```

and this is not:

```java
go(ready,
    run(
        alphabet, betamax, gamma
    )
);
```

A list of one element is not judged by this rule; guideline 3 covers a single element that spans lines, as in
`submit(() -> {` followed by the lambda's body.

**The trailing lambda.** By the same rule, a call with a lambda as its last argument and other arguments before it,
as in `map.computeIfAbsent(key, k -> {`, puts every argument on its own line once the lambda spans lines. This is the
contract as written; whether this common form deserves an exception is an open question.

**`key-value-pairs`.** When a key-value list's elements span lines, its pairs take the first of these layouts that
fits:
1. **Aligned pairs.** Each pair is on a line of its own. Spaces after each key's comma start the values in one column,
   one space after the comma of the longest key. When every value is a number literal, possibly negative, and numeric
   alignment is on, the numbers are aligned within that column as guideline 11 aligns them: on the decimal point, or on
   the right for integers, ignoring a type suffix such as `L` or `d`. When every key is a number, the keys are aligned
   the same way within their own column, each indented as far as that requires, and the values start one space after
   the widest of them. When the numbers' lines would then not fit, but the columns do, the numbers start their column
   like other keys and values.
2. **Pairs without alignment.** Only with `key-value-alignment` set to `preferred`: each pair is on a line of its own,
   with one space after each key's comma.
3. **Keys and values apart.** Each key and each value is on a line of its own, each value one unit deeper than its
   key.

With a maximum line length of 50, the first of these maps takes aligned pairs, and the second's aligned pairs do not
fit:

```java
Map<String, Integer> sizes = Map.of(
    "one",       1,
    "eleven",   11,
    "hundred", 100
);

Map<String, String> settings = Map.of(
    "source-level",
        "a release number, or 0 to infer it",
    "encoding",
        "a JVM charset name"
);
```

- **What fits.** The pairs fit on lines of their own when every key and every value is written on one line, no
  comment lies between a key and its value, and every pair's line fits the maximum line length. A pair's line is
  measured at the keys' indentation, with the comma after the value and a comment that ends the line. A value that
  spans lines, such as a lambda with a block body or a nested map spread over lines, therefore leads to the third
  layout.
- **One layout, not a choice.** Only the first layout that fits is accepted. Aligned pairs that fit are required
  even where keys and values were written apart, and keys and values apart are accepted only where no pair layout
  fits. A list's layout follows from its content and the line length, like numeric alignment, so that a map reads the
  same wherever it is.
- **What repair writes.** It breaks the line before each key that does not begin one, indents numeric keys as their
  alignment requires, and either joins each value to its key's line with the spaces of its layout or breaks the line
  before each value. When a key or a split value follows the closing delimiter of a multiline comment, the break goes
  after the comment, preserving its text and keeping it with the preceding separator. A comma that begins a line moves
  to the end of the line before it, unless a comment lies before it; that finding is not repairable. The block layout
  rules then indent the lines: a value on a line of its own is indented exactly one unit deeper than its key's first
  line, a value this rule moves to its key's line is not judged where it begins a line, and an aligned numeric key
  may be indented deeper than the list's other elements.
- **Not judged.** A list on one line, and a list with all its elements on one line after the opening parenthesis,
  the compact form of guideline 5, do not span lines. A map with a single pair is written on one line, as
  `Map.of("key", 1)`, or in the compact form; it is never split while it fits.

**`numeric-alignment` (guideline 11).** It applies when numeric alignment is on, to a list of number literals whose
rows each start a line: a packed list, or a list that spans lines with one number on each line, a column of one. The
numbers of a key-value list are aligned by `key-value-pairs` instead.

```java
long[] powers = {
       1L,
      10L,
     100L,
    1000L,
};
```

- **The alignment.** Each column is aligned on the decimal point, or on the right for integers, ignoring a type suffix
  such as `L` or `d`.
- **What repair writes.** It rewrites each row's whitespace, and keeps the number of elements on each row. The rows
  keep the indentation that leaves the widest first number where it is, so alignment only ever adds indentation,
  which guideline 1 allows. The block layout rules accept that indentation for the aligned numbers, also in an
  argument list, where the other elements share one indentation.
- **When it is skipped.** When an aligned row would exceed the maximum line length, or the list holds a comment
  anywhere, such as a row label like `/*0*/` or a column header.

**`trailing-comma` (guideline 4).** It applies to the lists that Java lets end with a comma: array initializers, also
as an annotation's value, and enum constants. The `trailing-commas` setting decides:
- **`required`, the default.** A list whose closing marker begins its line ends with a comma after its last element,
  so that an element added or moved after the last one changes no line but its own. The closing marker is the
  initializer's <code>}</code>, or, for enum constants, the enum's <code>}</code> or the `;` before its other members:
  `B,` and a `;` on the next line, but `B;` on one line is left alone. Repair inserts the comma right after the last
  element, before a comment that ends its line. A list on one line is not judged, and neither is a list whose last
  element closes a block opened on the list's opening line, as in `{{` … `}}`: its markers close together without a
  comma (guideline 3).
- **`forbidden`.** No such list ends with a comma; repair removes it.
- **`any`.** Either is accepted.

**`statement-per-line`.** Two statements, members, or imports of one container do not share a line. Repair breaks the
line before the second. Enum constants and record components are lists, not statements.

**Bodies written on one line.** A body on one line may hold several statements or members only when everything fits
on that line, the statement or declaration it belongs to included:

```java
public Entry(K key, V value) { this.key = key; this.value = value; }
```

- **Which statement.** For a lambda that is an argument, it is the statement that holds the call. Annotations on the
  lines before a declaration do not count.
- **Otherwise.** The form is neither allowed nor ever produced. Repair expands the body in one step: its opening brace
  ends its line, each statement starts a line, and its closing brace starts a line at the opening line's indentation.
- A Unicode escape that javac reads as a line terminator already separates Java statement tokens. Repair preserves
  that escape and can expand the other boundaries of the body. A finding that has no eligible edit stays in the report.

## Tests

- Lists spanning lines repaired to one element per line, and no mixed forms.
- A leading comma moved, and a comment after a comma kept on its line.
- `implements` lists, enum constants, and resources.
- Packed lists left packed.
- Key-value lists: each of their layouts, with `key-value-alignment` `required` and `preferred`; numbers aligned on
  their decimal points or on the right, on the left when numeric alignment is off, when a value is not a number, and
  when aligning them would not fit; numeric keys aligned the same way; maps on one line and in the compact form left
  alone; a single pair; leading commas and comments; a value that spans lines; library factories; and
  `Map.ofEntries`, a plain list.
- Pairs found by their literal keys: in calls and array initializers, after elements laid out one per line, in a
  packed list, and with a trailing comma; and plain lists kept plain: literals all alike, a single pair, repeated
  keys, `null` among strings, `boolean` flags, and values like their keys.
- Numeric alignment of packed lists and of lists with one number per line, in arrays and in argument lists, also
  with a trailing comma, and none when it is off.
- Trailing commas required where the closing marker begins its line: one element per line, the compact form, an
  annotation's array, enum constants before <code>}</code> and before a `;` on its own line, and a comment after the
  last element; none for a list on one line, for `B;`, or for blocks that close together; removed when forbidden,
  and either accepted with `any`.
- Statements split; one-line bodies kept when they fit with their statement, and expanded otherwise.
