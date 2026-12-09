# Java style survey

This survey compares what Java style guides and formatters require with what the 2π Code Humanizer
covers, so that differences are chosen and gaps are known. The 2π Code Humanizer may differ on purpose; this records where.

## Sources

- **[Google Java Style Guide](https://google.github.io/styleguide/javaguide.html)**, with its formatter
  google-java-format.
- **[Oracle Code Conventions for Java](https://www.oracle.com/java/technologies/javase/codeconventions-contents.html)**,
  from 1997 and the origin of most later guides.
- **[Checkstyle's standard checks](https://checkstyle.org/checks.html)**, which encode both of the above.
- **[palantir-java-format](https://github.com/palantir/palantir-java-format)**: google-java-format at 120 columns,
  friendlier to lambdas and call chains.
- **[spring-javaformat](https://github.com/spring-io/spring-javaformat)**: the Spring projects' formatter, with tabs.
- **[AOSP Java code style](https://source.android.com/docs/setup/contribute/code-style)**: Android's conventions.

## Where the 2π Code Humanizer agrees

| Topic | Others | The 2π Code Humanizer |
|---|---|---|
| One statement per line | All | `statement-per-line`; a one-line body only when its whole statement fits |
| One variable per declaration | Google, Oracle, Checkstyle `MultipleVariableDeclarations` | `single-declaration`, split when configured |
| Modifier order | JLS order: Google, Checkstyle `ModifierOrder` | `modifier-order` |
| No wildcard imports | Google, Checkstyle `AvoidStarImport` | `star-import`, reported |
| One top-level type per file | Google, Checkstyle `OuterTypeNumber` and `OneTopLevelClass` | `top-level-type-name`, reported |
| Space after a keyword before `(` and `{`, around binary operators, after `,` and `;`, after a cast | Google, Oracle | `whitespace-required`; the cast's space is configurable and on by default |
| No space between a method name and `(`, around `.` and `::`, after a unary operator | Google, Oracle | `whitespace-forbidden` |
| Spaces just inside an array initializer's braces | Google: optional | Configurable; on by default |
| Horizontal alignment | Google: permitted, never required | Allowed (guideline 8); numbers of packed lists aligned |
| Continuation indentation added once, not per break | Google's "+4 from the original line" | Continuation indentation 0, 1, or 2 units, once per statement |
| Comments indented like the code they precede | Checkstyle `CommentsIndentation` | Comment lines move with the next code line |

## Where the 2π Code Humanizer differs on purpose

| Topic | Others | The 2π Code Humanizer |
|---|---|---|
| Where a long line breaks | Before an operator, after a comma, at the highest level (Oracle, Google) | At structural boundaries: before an outer operator, which takes priority over the delimiters inside its operands, or by opening a block such as `()` or bracing a one-statement body (guideline 5). |
| Continuation indentation | +4 from the line (Google), 8 spaces (Oracle, AOSP) | Paragraph style, 0, by default; 1 or 2 units configurable |
| Braces on single-statement bodies | Always (Google, Checkstyle `NeedBraces`) | Required when the statement spans lines; a one-line `if (a) b();` stays |
| Column limit | 80 (Oracle), 100 (Google, AOSP), 120 (palantir) | Chosen from the code base's statistics by default |
| Opening brace on its own line | Never (Google K&R) | Avoided by default; allowed by configuration |
| Spaces inside expression parentheses | Never (Google, Oracle, Checkstyle `ParenPad`) | Never by default; `required` or `any` by configuration, as hibernate-core writes them |
| Annotations of a class or method | One per line (Google), a single parameterless one may share a method's line | Stay where they are when they fit; a spread annotation has its lines to itself |
| Empty blocks | May be concise, `{}` (Google) | Need a comment, except method bodies (`empty-block`) |

## Gaps, and what was decided

The gaps the survey found, and what was decided.

| Gap | Others | Decision |
|---|---|---|
| `package` and `import` lines over the limit | Never wrapped; exempt from the column limit (Google) | Adopted: never wrapped, exempt from `line-length` and from the statistics. |
| Other lines exempt from the limit | Long URLs in Javadoc, text blocks, shell command lines in comments (Google) | Adopted: such lines are accepted without a finding; see the [long lines design](../specs/long-lines.md#lines-exempt-from-the-limit). |
| C-style array declarations, `String args[]` | Forbidden (Google, Checkstyle `ArrayTypeStyle`) | Adopted, forbidden by default: `array-type-style`; mixing dimensions in one declaration only when configured. |
| `long` literal suffix | Upper-case `L` (Google, Checkstyle `UpperEll`) | Adopted: `long-suffix`. A suffix is never added to an `int` literal; no formatter surveyed adds one. |
| Blank lines between members | One between members, optional between fields (Google); one between methods, two between sections (Oracle); Checkstyle `EmptyLineSeparator` | Adopted: a blank line between members when either spans lines, Javadoc included, none required between one-line members; one blank line in a row, two allowed by a setting. |
| Import order and grouping | Static imports first, then the rest, each in ASCII order, one blank line between (Google) | Adopted, Google's order: `import-order`. |
| Unnecessary semicolons | Checkstyle `UnnecessarySemicolonAfterTypeMemberDeclaration` and its siblings | Adopted: `stray-semicolon` removes them. |
| Final newline and line terminators | Checkstyle `NewlineAtEndOfFile` | Adopted: `final-newline`, forced, allowed, or prohibited; allowed by default. |
| Space around `//` | Before and after the `//` of a comment (Google) | Adopted: `line-comment-space`. |
| Javadoc layout | Paragraphs, block-tag order, continuation indentation of tags, the summary fragment (Google 7, Checkstyle's Javadoc checks) | The 2π Code Humanizer's own design, with Google's where it agrees: the [comments and Javadoc design](../specs/comments-and-javadoc.md). |
| Regions left unformatted | `@formatter:off` and `@formatter:on` comments (spring-javaformat, Eclipse, IntelliJ) | Adopted: the markers are honored. Generated code is not exempt; code regenerated at build time belongs in a source tree that is not formatted. |
| Order of class contents, overloads kept together | Logical order, overloads never split (Google, Checkstyle `OverloadMethodsDeclarationOrder`) | Adopted: `overloads-together`; members move only when `reorder-overloads` allows it. |
| `switch` fall-through and `default` | A comment on fall-through and a `default` label (Google) | Out of scope: semantics more than layout. A conversion of `switch` statements without fall-through to the arrow form may be offered as a setting later. |
| Lambda arrow and chains | No break next to a lambda's arrow, except after it before a single expression (Google); lambda- and chain-friendly breaking (palantir) | The arrow is not a candidate break; a method chain's lines are continuation lines (guideline 6). |
