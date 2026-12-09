# Comments and Javadoc design

Rule group E8, on the [rule engine](rule-engine.md): comments, and documentation comments
in particular.

## Goal

Check and repair comments: the spaces around `//`, comments that make a line too long, and documentation comments,
whose shape, tags, and text follow rules of their own. Several rules, each dedicated to one part, rather than one.

## Comments other than documentation

**Rewrapped only when a line is too long, never reworded.** A line comment run or block comment keeps its text and
its lines until one of its lines exceeds the limit. Then comment reflow rewraps that paragraph between words when the
text reads as prose and not as commented-out code; otherwise the line is reported with the reason it stays. See the
[comment reflow design](comment-reflow.md).

**`line-comment-space`.** A `//` that follows code is preceded by a space, and every `//` is followed by one. An empty
comment, a line of slashes, and the markers that tools read without a space, `//$NON-NLS-1$` and `//noinspection`,
stay as written. The rule is in the [whitespace rules](whitespace-rules.md).

**Moving a comment that ends a line.** A comment stays at the end of its line where it can. When the line's code fits
the limit and the comment does not, the comment moves:
1. It stays inside the block it is in, never moving to an outer, inner, or sibling block.
2. It moves to a line of its own before the first line of the unit the line's code ends, such as the statement that
   `});` ends, which may be lines above. When that unit does not begin its line, the line is split first, after the
   opening marker of the block that begins earlier on it. After an opening marker that ends the line, the comment
   belongs to that block and becomes its first line. A blank line goes before a comment moved up, so that it reads as
   a heading of the line, unless the line before is blank, holds only a comment, or opens the block.

The rule is part of `line-length`, in the [long lines design](long-lines.md). Splitting a declaration whose
variables have comments of their own, `long c, // first` and `d; // second`, gives each declaration its comment at
the end; if those lines are too long, the comments then move:

```java
// first
long c;

// second
long d;
```

**Regions left unformatted.** Comments that hold `@formatter:off` and `@formatter:on` mark lines that no rule checks
or repairs, as the [rule engine](rule-engine.md) describes.

## Documentation comments

### `javadoc-shape`

A documentation comment with its own line shares the indentation of the type or member it documents. When the
declaration starts with an annotation, the comment aligns with that first line. For Markdown documentation, repair
adjusts the indentation before each consecutive `///` and preserves the text after the slashes.

A `/**` comment that begins its line spans lines:

```java
/**
 * The name.
 */
```

- `/**` is alone on the first line, and `*/` alone on the last, one column deeper.
- Each line between begins with `*`, aligned under the first `*`, followed by a space and the text, or by nothing on
  an empty line.
- Blank lines at the start and the end of the text are dropped.
- A one-line comment, such as `/** The name. */`, is spread over three lines.

Repair rewrites the comment's margins and keeps the text after each `*` as written, so the content of `<pre>`
sections and `{@code}` keeps its spacing; only its margin follows the comment's indentation. Outside `<pre>`, a `*`
directly followed by text gets a space after it. A line without `*` gets one; inside a `<pre>` section that would
change the preformatted text, so such a comment is reported and left alone. A comment that follows code on its line,
or holds no text, is not judged.

### `javadoc-tags`

A documentation comment of a method, constructor, class, interface, or record, whatever its visibility, `private`
included, has:
- a `@param name` tag for each parameter and record component;
- a `@param <T>` tag for each type parameter;
- a `@throws` or `@exception` tag for each exception its `throws` clause names.

A record's component list is read from its declaration header, including when an annotation above it refers to
the record by name.

A missing tag is reported and not repaired: repair cannot say what a parameter means or when an exception is thrown.
The finding names the tag, and its explanation says what to write. A method marked `@Override`, or whose comment uses
`{@inheritDoc}`, inherits its tags and is not judged. A declaration without a documentation comment is not judged
either; whether a declaration must have one is not decided here.

### HTML

Documentation comments with `/**` are HTML. The formatter understands the tags that code actually uses; counted over
the corpus, these are:
- **Blocks:** `<p>`, `<ul>`, `<ol>`, `<li>`, `<pre>`, `<h2>` to `<h4>`, `<table>`, `<tr>`, `<td>`, `<th>`, `<dl>`,
  `<dt>`, `<dd>`, and `<br>`.
- **Inline:** `<a>`, `<em>`, `<i>`, `<b>`, `<strong>`, `<code>`, `<u>`, `<sub>`, and `<sup>`.

Any other markup, and the content of `<pre>` and `{@code}`, is kept as written. What looks like markup inside
`<pre>`, such as an XML sample, is preformatted text.

### `javadoc-form`

On demand, documentation comments are converted to one form: `kept`, the default, leaves each as written; `block`
writes `/** */` comments with HTML; `markdown` writes `///` comments with Markdown, which Java 23 and later read.
Converting to `markdown` applies only to files read at source level 23 or later; at an earlier level a `///` comment
is not documentation. The conversion maps what has a direct equivalent and keeps the rest as HTML, which Markdown
documentation comments accept:

| HTML | Markdown |
|---|---|
| A paragraph break, `<p>` | A blank line |
| `{@code text}`, `<code>text</code>` | `` `text` `` |
| `<em>`, `<i>` | `_text_` |
| `<b>`, `<strong>` | `**text**` |
| `<pre>{@code ...}</pre>`, `<pre>...</pre>` | A fenced code block |
| `<ul><li>`, `<ol><li>` | `- item`, `1. item` |
| `<h2>` to `<h4>` | `##` to `####` |
| `{@link Type#member}` | `[Type#member]` |
| `{@link Type#member label}` | `[label][Type#member]` |

Block tags such as `@param` are the same in both forms. The conversion changes the words of comments, so the
evaluation harness's comment invariant cannot vouch for it; it is checked by its own tests and by reading, and is
never part of the default repair.

When converting to `block`, repair leaves a Markdown comment in place and reports it if its contents would end the
generated Java comment early. This also applies when Java's Unicode escape processing produces the terminator.

### `javadoc-block-tag-layout`

Prose block tags in `/** */` documentation follow one of two layouts:

- **Compact.** Each tag and description fits on one line. Consecutive tags of the same name touch, and a blank line
  separates groups of different names.
- **Expanded.** Each signature, such as `@param name` or `@throws IOException`, has its own line. Descriptions are
  indented one unit from the comment's text margin and wrap at the configured line limit. One blank line separates
  adjacent tags.

The `javadoc-block-tag-layout` setting accepts `auto`, `compact`, and `expanded`. The default, `auto`, preserves
either valid form and expands the section when a tag is already wrapped or too long for one line. `compact` joins
descriptions when every tag fits. `expanded` uses a separate signature and description even when the tag fits inline.
The description's indentation follows `indent`, independently of `continuation`. Repair retains valid wrapping
within the selected layout.

The formatter uses javac's documentation tree to identify block tags and their signatures. It keeps parameter names,
type parameters, exception names, and references with their tags. Single-line inline links and code spans are kept
intact. Paragraphs, preformatted tag descriptions, and unsupported markup retain their text layout. The rule applies
with `javadoc-tags: off`. Markdown `///` documentation keeps its block-tag layout because indentation can change
how its descriptions render.

### General text

The paragraph and heading rules below are designed but not built. They are not part of the current
`Javadoc` rule family. That implementation boundary is deliberate: documentation text has structure of its own,
and a whitespace rewriter must not guess where prose ends and code, a table, a formula, or tool-owned syntax
begins. The `javadoc-text-wrap` rule below exists as [comment reflow](comment-reflow.md), part of `line-length`:
it rewraps a paragraph only from its long line on, keeps the structures listed here, and joins no lines.

#### Proposed document model

Building them needs a span-preserving documentation model beside the Java syntax model:

1. javac `DocTrees` supplies the documentation syntax and declaration association; exact source spans and trivia
   remain the authority for writing text back;
2. the model classifies paragraph text, headings, lists, tables, block-tag signatures and descriptions, inline
   tags, Markdown constructs, HTML constructs and opaque regions;
3. `{@code ...}`, `{@literal ...}`, `{@snippet ...}`, `<pre>...</pre>`, fenced code, unknown inline/block tags and
   unrecognized markup are opaque unless a dedicated rule understands them;
4. rules propose edits against that model, while the existing writer owns byte-preserving unchanged regions; and
5. repaired source is reparsed by both the Java parser and `DocTrees`, checked for the same documented declaration
   and documentation-node structure, and required to be idempotent.

The implementation should use the JDK's first-sentence facilities rather than detecting a period itself. In
particular, abbreviations, qualified names, inline tags and locale-sensitive sentence boundaries make a regular-
expression sentence splitter unsafe. The Java 25 `DocTrees` API exposes documentation kind, source positions and
the first-sentence operation for both `/** ... */` and `///` documentation.

#### Repair policy

The Humanizer does not canonicalize every documentation comment. It preserves any valid existing wrap and changes
only a region diagnosed by one named rule. A prose line may be reflowed only when the complete paragraph is
confidently classified as prose and contains no opaque construct whose whitespace might be meaningful. Otherwise
the tool reports the exact unsupported region and leaves it unchanged.

Tag completeness and prose quality remain separate concerns. `javadoc-tags` can prove that a declaration has the
required `@param`, `@return` or `@throws` coordinate; it cannot invent what that coordinate means. Missing or empty
descriptions are findings without automatic prose generation. Reordering is safe only by moving whole parsed tag
blocks while preserving their bytes. Unknown/custom tags anchor their relative positions rather than being sorted
through a guessed policy.

HTML and Markdown forms retain their current `kept` default. Adding/removing `<p>` or converting comment form is
an explicit opt-in transformation, not a side effect of wrapping. Markdown `///` comments are documentation only
at Java source level 23 or later and use their own block/list/table rules rather than HTML approximations.

**The first sentence.** It is clearly visible and separate from the rest, because Javadoc puts it in package and class
overviews.

**The rest of the first paragraph.** As HTML would render it, it is laid out as one paragraph with no blank lines
inside. A setting decides how it relates to the first sentence:
- it may continue the first sentence's line;
- it may follow on the next line, with no blank line between;
- it may need a blank line between.

**Paragraphs.** They are separated by blank lines.
- **`<p>` and `</p>`.** Enclosing paragraphs in them used to help. Whether it still does is to be found out. If it may
  matter to some, a setting decides, so that tags are neither inserted nor left out in the wrong cases.

**Markdown.** In Markdown doc comments, a heading such as `#` is preceded by exactly one blank line, and Markdown's
other usual practices apply.

**Further tag policy.** The planned ordering places block tags in the order `@param`, `@return`,
`@throws`, `@deprecated`, and a separate policy may require nonempty tag descriptions.

#### Proposed rules

Each rule can be built and qualified on its own:

1. **`javadoc-paragraphs`** recognizes paragraph boundaries and repairs only invalid blank-line structure without
   rewording or eagerly rewrapping valid text.
2. **`javadoc-first-sentence`** can require the JDK-recognized summary to remain visually discoverable. Its default
   `auto` mode accepts the summary inline, on its own line, or as its own paragraph when the surrounding form is
   unambiguous; stricter project choices are optional rather than canonical defaults.
3. **`javadoc-text-wrap`** minimally reflows confidently classified prose that exceeds the configured limit while
   preserving inline nodes and sentence/paragraph identity.
4. **`javadoc-tag-order`** moves complete known tag blocks into a configured order only where unknown tags do not
   make that move ambiguous.
5. **`javadoc-description`** reports missing tag descriptions. It is a checker only unless a human supplies text.
6. **`javadoc-markup`** validates supported HTML/Markdown block structure and reports unsupported or malformed
   constructs without guessing a repair.

Every one of these rules needs fixtures for abbreviations and qualified names, Unicode and entities, inline tags split over
lines, nested lists, Markdown and HTML tables, unknown tags, `@snippet`, `<pre>` and fenced code, malformed comments,
mixed line endings and comments whose apparent prose is actually code. Each repair fixture must prove exact
unchanged bytes outside the diagnosed span, Java/DocTree reparsing, documented-element identity and a second-pass
fixed point.

## Already in place elsewhere

- **Statistics.** The [code statistics](code-statistics.md) measure a comment line by its longest unit that cannot be
  broken, keeping a tag with its first argument, so prose that can be rewrapped does not set the automatic limit.
- **Blank lines.** Blank lines inside a comment belong to the comment. The rules for blank lines in code leave them
  alone.
