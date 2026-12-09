# Comment reflow design

Comment reflow lets `line-length` repair a comment line that is too long by rewrapping the comment's prose between
words. It follows the [constant string reflow](long-lines.md#constant-string-reflow): one setting with `off`, `auto`
and `on`, a conservative test of what may change, the exact reason in the finding when nothing changes, and checked
samples with a stable second pass. It implements the `javadoc-text-wrap` rule that the
[comments and Javadoc design](comments-and-javadoc.md#proposed-rules) proposed, for comments of every kind.

## Setting

`comment-reflow` takes `off`, `auto`, or `on`, and defaults to `auto`.

- `off` keeps every comment line as written. A long comment line is reported, and its finding says that the setting
  is off.
- `auto` rewraps the prose of documentation comments, `/** */` with HTML and `///` with Markdown, and of block and
  line comments that read as prose. A plain comment reads as prose when it has at least three words and at least two
  of every three of its words are plain words of letters, not identifiers, numbers, calls or operators.
- `on` also rewraps block and line comments that fail that prose test. Code, code examples, structure, tool
  directives and the other kept text below are kept in both enabled modes.

The automatic mode does not use the trained string classifier. Comments are written for readers, unlike string
literals, and the risk the string classifier guards against, embedded code, has its own test here: the
[commented-out code](#commented-out-code) check.

## What a comment is

Repair reads each comment as a unit of lines:

- **Traditional documentation**, a `/** */` comment whose text is HTML.
- **Markdown documentation**, a run of `///` lines at source level 23 or later. At an earlier level such a run is a
  run of line comments.
- **A block comment**, `/* */`, with or without a star at the start of each line.
- **A run of line comments**: consecutive lines that hold only a line comment, with the same indentation and the same
  number of slashes. A blank line, a line with code, or a different marker ends the run.

The unit's lines are divided into paragraphs. A blank comment line, a line kept as written, and the first and last
lines of a block or documentation comment, which hold its markers, separate paragraphs. A line that starts a list
item (`- `, `* `, `+ `, `•`, or a number with `.` or `)`), an HTML `<p>`, `<li>`, `<dt>` or `<dd>`, or a Markdown
block tag such as `@param` begins a paragraph of its own. A following line continues a paragraph when its prefix,
the indentation, comment marker and margin before its text, is the paragraph's: the first line's, or a wider one
after a list item or tag, and then that second line's. An explicit line break ends its paragraph: an HTML `<br>` at
the end of the line, or a Markdown line that ends with two spaces or a backslash.

## How a paragraph is rewrapped

Only a paragraph with a line over the limit changes, and only from its first long line that can be rewrapped on.

1. The long line keeps as many words as fit, filled greedily. Breaks are only at whitespace. An inline tag such as
   `{@code a + b}` or `{@link Map#get(Object) the getter}`, an HTML tag such as `<a href="...">`, a Markdown code span
   or link, and a URL are single words, however many spaces they hold.
2. When the long line ends in the middle of a phrase, after a letter or a digit, the words it no longer holds go to
   the start of the paragraph's next line, which can become long in turn and is rewrapped the same way. Otherwise the
   words take a new line of their own and the next line stays as written.
3. A new line takes the paragraph's continuation prefix: the prefix of its existing second line; for a one-line list
   item, the item's prefix with spaces under its text; for a one-line Markdown block tag, the continuation of the
   comment's other tags, or one indentation unit beyond the tag; and otherwise the line's own prefix.
4. A word that would change the comment's structure at the start of a line takes the words before it that cannot
   begin a line either, and the word before them, to the next line. It stays on its line when no earlier word of the
   line can begin the next. Such words are an `@` word in documentation, which would begin a block tag, and in
   Markdown a heading, quote, table, list marker, fence, or `===` or `---` underline.
5. The spaces between words that stay together are kept as written, and so are the two spaces that end a Markdown
   line with an explicit break: they stay at the end of the paragraph's last line.

A rewrap applies only when every line it writes fits the limit or holds one word. A word longer than the remaining
space keeps its line as written, and the finding remains with the reason that no break makes it fit.

### Why reflow splits and carries but does not join

The project principle is that valid human layout is preserved. A short line inside a paragraph is valid: it can be a
deliberate break, one sentence or clause per line, an aligned enumeration without markup, or a line that keeps a
term with its definition. Text alone cannot tell such a break from one left by an earlier wrap, so reflow never joins
two lines that both fit.

Splitting the long line is what the limit requires. Its words have to go somewhere, and the choice between the next
line and a new line follows the long line's last character. A line that ends after a letter or a digit was broken in
the middle of a phrase, usually by an earlier wrap at another width; its words read on with the next line, and putting
them there keeps the paragraph filled instead of alternating long and short lines. A line that ends with punctuation
may end a sentence or clause on purpose, so the words get a line of their own and the break after them stays.
Explicit formatting, `format` and `--reformat`, behaves as repair does: it does not repack comments that already fit.

## What is kept as written

Each kept line's finding names its reason, and the explanation's `fix` line says what to do instead
([explanations](#explanations)).

- **Code examples.** `<pre>` sections, `{@code}`, `{@literal}` and `{@snippet}` tags that span lines, Markdown
  fences, indented code (four columns beyond the comment's margin, after a blank line or other kept line in Markdown),
  and shell commands that begin with `$ `. The lines of `<pre>` sections, fences and shell commands are already exempt
  from the limit; the others are reported with this reason. None of these is ever parsed or rewrapped: most such
  examples are fragments that javac could not read as complete Java.
- **Commented-out code**, as the next section describes.
- **The block tags of traditional documentation**, from the first block tag to the end of the comment.
  [`javadoc-block-tag-layout`](comments-and-javadoc.md#javadoc-block-tag-layout) owns their layout: in its default
  `auto` mode it expands a section whose tag is too long and wraps the descriptions one unit under their signatures.
  A tag it keeps, such as an unknown tag, is reported with this reason. Markdown block tags have no such rule and are
  rewrapped as paragraphs.
- **Structure.** HTML headings, tables, and block elements other than `<p>`, `<li>`, `<dt>` and `<dd>`; Markdown
  headings, block quotes, tables, HTML blocks and link reference definitions; columns aligned with two or more
  spaces, table rows that begin with `|`, and decoration rows of punctuation, in plain comments; an inline tag, HTML
  tag, code span or link that does not close on its line.
- **Tool directives**, such as `noinspection`, `@formatter:`, `$NON-NLS`, `NOSONAR`, `NOPMD`, `CHECKSTYLE`,
  `spotless:` and `language=`.
- **Unicode escapes.** A comment that spells characters with `\u` escapes keeps its spelling, since an escape can
  stand for a line terminator.
- **Markers and margins.** The first and last lines of a block or documentation comment when they hold text, a
  comment on one line with both markers, a comment after code, and a documentation line whose margin is not the one
  [`javadoc-shape`](comments-and-javadoc.md#javadoc-shape) writes. When that rule repairs the margin or spreads the
  markers onto lines of their own, a later pass rewraps the text.

### Commented-out code

A paragraph reads as code when either test says so, and is then kept with its own reason. For documentation, inline
tags, HTML tags and code spans are replaced by a word first, so that their punctuation does not count.

1. **Structural signals.** A line that ends with `;` or `{` or begins with `}`, or that begins with an `import` or
   `package` declaration, `if`, `for`, `while`, `switch`, `synchronized` or `catch` and a parenthesis, an access
   modifier and a declaration, or an annotation.
2. **javac.** When the text holds one of `;`, `{`, `}`, `(`, `)` or `=`, javac parses it, without attribution, as a
   compilation unit, as class members, as statements of a method body, and as a parenthesized expression. A parse
   without errors in any of them marks the text as code.

When either test is unsure, the text counts as code. Prose that mentions code, such as `call {@code foo()} first`,
still reads as prose. Verdicts are cached by text, because successive repair passes ask about the same paragraphs.

## Explanations

A long comment line that is not rewrapped gets a finding whose message ends with `comment text is not rewrapped:`
and its reason, and whose explanation topic is `line-length.comment-<reason>`. Reports show that topic's `fix`
instead of the expression-splitting advice of `line-length`: `off`, `code`, `commented-out-code`, `block-tags`,
`structure`, `not-prose`, `unbreakable`, `margin`, `directive`, and `escapes`. A test requires an explanation for
every reason. A line that reflow rewraps is reported as repairable, with `its comment text can be rewrapped between
words`.

## Edits and invariants

A rewrap of a block or documentation comment replaces the comment token, whose bytes outside the rewrapped lines stay
the same. A rewrap of a run of line comments replaces the rewrapped lines. The new lines use the first rewrapped
line's terminator, or the file's first one for a last line without a terminator. A file without any line terminator
gets line feeds, as the other rules' edits do. Under a changed-line selection with
strict spillover, a block comment's rewrap is reported as reaching outside the selection when the comment has lines
outside it.

Rewrapping keeps every word and its order, so the harness's comment invariant (I7) holds, and documentation compared
with collapsed whitespace stays attached to the same declaration. A second pass finds nothing to change: every
rewrapped line fits or holds one word.

## Interaction with the other rules

- **Moving a trailing comment.** A comment after code is moved first, as before. Reflow reads only lines without
  code.
- **Floors and statistics.** A comment line whose longest unit is over the limit stays exempt, and a line of a
  `<pre>` section, fence or shell command keeps its fixed floor. The automatic limit is unchanged.
- **`javadoc-shape`** prepares margins and markers. **`javadoc-block-tag-layout`** owns traditional block tags.
- **Constant strings** are rewrapped by string reflow, which comments inside a concatenation still protect.

## Limits

- Lines are never joined, so a paragraph wrapped at a wider limit can keep a short line after each split line that
  ended with punctuation.
- The prose test of the automatic mode and the structural signals are heuristics. They err toward keeping text.
- Lists nested more deeply than one level, and Markdown lazy continuation lines that are indented further, are
  rewrapped as paragraphs of their own.
- Reflow does not reword, reorder tags, add `<p>`, or decide where a first sentence ends; those remain the proposed
  `javadoc-paragraphs`, `javadoc-first-sentence` and `javadoc-tag-order` rules.

## Tests

The samples pair each input with its expected output and report, and `SamplesTest` requires a stable second pass:

- [`comment-reflow-javadoc`](../../samples/input/comment-reflow-javadoc/) rewraps documentation with all rules on:
  carried and new lines, `<p>` and list paragraphs, inline tags and links, `@` words, margins repaired by
  `javadoc-shape` first, block tags laid out by `javadoc-block-tag-layout`, and kept headings, tables, `<pre>`,
  multi-line `{@code}` and `{@snippet}`, unclosed markup, commented-out code, directives and unknown tags.
- [`comment-reflow-markdown`](../../samples/input/comment-reflow-markdown/) covers `///` paragraphs, list items,
  code spans and links, block tags with and without existing continuations, hard breaks, and kept headings, tables,
  quotes, HTML, fences and indented code.
- [`comment-reflow-plain`](../../samples/input/comment-reflow-plain/) covers line comment runs and where they end,
  block comments with and without stars, comments that share a line with code, list items, tabs, a CRLF file whose
  last line has no terminator, a file with no terminator at all, and kept commented-out code, tables, decorations,
  directives, Unicode escapes, indented examples, shell commands, and lines with both markers.
- [`comment-reflow-legacy-markdown`](../../samples/input/comment-reflow-legacy-markdown/) reads the Markdown
  sample at source level 17, where its `///` lines are runs of line comments.
- [`comment-reflow-on`](../../samples/input/comment-reflow-on/) and
  [`comment-reflow-off`](../../samples/input/comment-reflow-off/) run the same inputs with the other modes.

`CommentReflowTest` checks the findings' topics and explanations on the same files, and `CommentedCodeTest` checks the
code tests on prose, fragments, and each place Java code can stand.
