// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rewraps the prose of a comment whose line exceeds the maximum line length. A comment is read as paragraphs:
 * documentation comments in {@code /** *}{@code /} with HTML, Markdown documentation in {@code ///} lines, block
 * comments, and runs of line comments. A paragraph is rewrapped from its first long line on, at spaces between words,
 * never inside an inline tag, an HTML tag, a Markdown code span or link, or a URL. The words a long line no longer
 * holds continue on the paragraph's next line when the long line ends in the middle of a phrase, and otherwise take a
 * line of their own, so that a break after punctuation stays where its author put it. No other lines are joined.
 *
 * <p>Code examples, tables, headings, the block tags of traditional documentation, tool directives, and text that
 * reads as commented-out Java are kept as written; the line-length finding names the reason.
 */
final class CommentReflow {

    /**
     * Why a long comment line is not rewrapped.
     */
    enum Reason {
        /**
         * The setting {@code comment-reflow} is {@code off}.
         */
        DISABLED("off", "comment-reflow is off"),

        /**
         * The line belongs to a code example: a {@code <pre>} section, an inline tag with code spanning lines, a
         * Markdown fence, indented code, or a shell command.
         */
        CODE("code", "the line belongs to a code example"),

        /**
         * The paragraph reads as commented-out Java.
         */
        COMMENTED_OUT_CODE("commented-out-code", "the comment reads as commented-out code"),

        /**
         * The line belongs to the block tags of a traditional documentation comment.
         */
        BLOCK_TAGS("block-tags", "javadoc-block-tag-layout lays out these block tags"),

        /**
         * The line's breaks carry structure: a table, a heading, aligned columns, a block quote, or markup.
         */
        STRUCTURE("structure", "its line breaks carry structure"),

        /**
         * Automatic reflow does not recognize the comment as prose.
         */
        NOT_PROSE("not-prose", "automatic comment reflow keeps comments that do not read as prose"),

        /**
         * No break between words makes the line fit.
         */
        UNBREAKABLE("unbreakable", "no break between words makes it fit"),

        /**
         * The comment's markers, margins, or line endings are not in a form that rewrapping keeps.
         */
        MARGIN("margin", "its comment markers or margins keep it from being rewrapped"),

        /**
         * The comment holds a directive that a tool reads.
         */
        DIRECTIVE("directive", "the comment holds a tool directive"),

        /**
         * The comment spells characters with Unicode escapes.
         */
        ESCAPES("escapes", "the comment spells characters with Unicode escapes");

        private final String topic;
        private final String detail;

        /**
         * Creates a reason.
         *
         * @param name the reason's name in its explanation's topic
         * @param detail what the finding says about the reason
         */
        Reason(String name, String detail) {
            this.topic = LongLines.LENGTH + ".comment-" + name;
            this.detail = detail;
        }

        /**
         * The explanation topic of a finding with this reason.
         *
         * @return the topic
         */
        String topic() {
            return topic;
        }

        /**
         * What a finding says about the reason.
         *
         * @return the words that complete "comment text is not rewrapped:"
         */
        String detail() {
            return detail;
        }
    }

    /**
     * What rewrapping a long comment line does: an edit, or the reason there is none.
     *
     * @param edit the edit that rewraps the line's paragraph, or {@code null}
     * @param reason why there is no edit, or {@code null}
     */
    record Outcome(Edit edit, Reason reason) {
    }

    /**
     * The kinds of comment, which differ in how their text is structured.
     */
    private enum Style {
        /**
         * A traditional documentation comment, whose text is HTML.
         */
        DOC,

        /**
         * Markdown documentation, a run of {@code ///} lines at source level 23 or later.
         */
        MARKDOWN,

        /**
         * A block comment.
         */
        BLOCK,

        /**
         * A run of line comments.
         */
        LINE,
    }

    /**
     * One physical line of a comment.
     *
     * @param line the line
     * @param prefix the text before the comment's text on the line: indentation, comment marker, and margin
     * @param text the comment's text on the line, without surrounding whitespace
     * @param words the text's words, or {@code null} for a line kept as written or one that separates paragraphs
     * @param kept why the line cannot be rewrapped, or {@code null} for prose
     * @param starts whether the line begins a paragraph of its own, such as a list item or a tag
     * @param breaks whether the line ends its paragraph with an explicit line break
     * @param hanging the prefix of the lines that continue a paragraph this line starts, or {@code null}
     */
    private record Row(
        Layout.Line line,
        String prefix,
        String text,
        List<Word> words,
        Reason kept,
        boolean starts,
        boolean breaks,
        String hanging
    ) {
    }

    /**
     * A word of a comment, with the whitespace before it in the source.
     *
     * @param text the word, which holds spaces inside an inline tag, an HTML tag, or a Markdown code span or link
     * @param space the whitespace that separates it from the previous word on its line
     */
    private record Word(String text, String space) {
    }

    /**
     * Consecutive lines whose prose reads as one, which reflow may rewrap.
     */
    private static final class Paragraph {

        private final List<Row> rows = new ArrayList<>();

        /**
         * The prefix of the lines after the first, once a second line has set it.
         */
        private String continuation;

        /**
         * Starts a paragraph with its first line.
         *
         * @param first the first line
         */
        Paragraph(Row first) {
            rows.add(first);
        }
    }

    /**
     * A comment, or a run of line comments, divided into paragraphs.
     *
     * @param style the kind of comment
     * @param token the comment token of a block or documentation comment, or {@code null} for a run of lines
     * @param rows the comment's lines
     * @param paragraphs each prose line's paragraph, by line number
     */
    private record Unit(Style style, Token token, List<Row> rows, Map<Integer, Paragraph> paragraphs) {
    }

    /**
     * Text that a tool reads in a comment.
     */
    private static final Pattern DIRECTIVE = Pattern.compile(
        "@formatter:|\\bnoinspection\\b|\\$NON-NLS|NOSONAR|NOPMD|CHECKSTYLE|spotless:|\\blanguage=|eslint-"
    );

    /**
     * An HTML element that begins a block, at the start of a documentation comment line.
     */
    private static final Pattern HTML_BLOCK = Pattern.compile(
        "^<(/?)(p|ul|ol|li|dl|dt|dd|h[1-6]|table|thead|tbody|tfoot|tr|td|th|caption|blockquote|div|section|hr|br|pre"
        + "|figure|figcaption|details|summary)\\b[^>]*+>",

        Pattern.CASE_INSENSITIVE
    );

    /**
     * The HTML elements whose start tag begins a paragraph of prose.
     */
    private static final Set<String> PARAGRAPHS = Set.of("p", "li", "dt", "dd");

    /**
     * A line that holds only HTML tags.
     */
    private static final Pattern ONLY_TAGS = Pattern.compile("^(?:<[^<>]*+>\\s*)+$");

    /**
     * An explicit HTML line break at the end of a line.
     */
    private static final Pattern HTML_BREAK = Pattern.compile("<br\\s*/?>$", Pattern.CASE_INSENSITIVE);

    /**
     * The marker of a list item and the spaces after it.
     */
    private static final Pattern LIST_ITEM = Pattern.compile("^(?:[-*+•]|\\d{1,9}[.)])\\s+");

    /**
     * A Markdown heading, block quote, table row or delimiter, HTML block, or link reference definition.
     */
    private static final Pattern MARKDOWN_STRUCTURE = Pattern.compile(
        "^(?:#{1,6}(?:\\s|$)|[>|<]|\\[[^\\]]++]:|[ :-]*+-[ :-]*+\\|)"
    );

    /**
     * A Markdown thematic break.
     */
    private static final Pattern THEMATIC_BREAK = Pattern.compile("^([-*_])(?:\\s*+\\1){2,}+\\s*+$");

    /**
     * A row of punctuation that decorates a plain comment.
     */
    private static final Pattern DECORATION = Pattern.compile("^[\\p{Punct}\\s]{3,}+$");

    /**
     * Two spaces or more between words: columns aligned by hand.
     */
    private static final Pattern ALIGNED = Pattern.compile("\\S {2,}+\\S");

    /**
     * A block tag at the start of a documentation line.
     */
    private static final Pattern BLOCK_TAG = Pattern.compile("^@[A-Za-z]");

    /**
     * A word that changes the structure of Markdown documentation when it begins a line.
     */
    private static final Pattern MARKDOWN_LINE_START = Pattern.compile(
        "^(?:[@#>|]|[-*+]$|\\d{1,9}[.)]$|```|~~~|[=-]++$)"
    );

    /**
     * Inline tags, HTML tags, and code spans, whose punctuation does not make prose read as code.
     */
    private static final Pattern MARKUP = Pattern.compile(
        "\\{@[^{}]*+(?:\\{[^{}]*+}[^{}]*+)*+}|<[^<>]*+>|`[^`]*+`"
    );

    /**
     * A plain word of prose: letters, with apostrophes or hyphens inside, between optional opening and closing
     * punctuation.
     */
    private static final Pattern PROSE_WORD = Pattern.compile(
        "^[(\"'“‘]*+\\p{L}[\\p{L}\\p{M}]*+(?:['’-]\\p{L}[\\p{L}\\p{M}]*+)*+[.,;:!?)\"'”’]*+$"
    );

    /**
     * A line terminator, for finding the first one of a text.
     */
    private static final Pattern TERMINATOR = Pattern.compile("\r\n|\r|\n");

    private final Layout layout;
    private final Configuration.CommentReflow mode;
    private final int max;
    private final String fileTerminator;

    /**
     * The comments read so far, by the offset of their token or of their first line; a block comment never starts the
     * line of a run of line comments, so the offsets do not collide.
     */
    private final Map<Integer, Unit> units = new HashMap<>();

    /**
     * Reads a file's comments as they are needed.
     *
     * @param layout the file's layout
     */
    CommentReflow(Layout layout) {
        this.layout = layout;
        this.mode = layout.config().commentReflow();
        this.max = layout.config().maxLineLength();
        Matcher terminator = TERMINATOR.matcher(layout.text());
        // Like the other rules, a file without any line terminator gets line feeds.
        this.fileTerminator = terminator.find() ? terminator.group() : "\n";
    }

    /**
     * The edit that rewraps the paragraph of a long comment line, or why there is none.
     *
     * @param line a line without code, or one that starts inside a comment, that is longer than the maximum
     *
     * @return the outcome
     */
    Outcome at(Layout.Line line) {
        if (mode == Configuration.CommentReflow.OFF) {
            return new Outcome(null, Reason.DISABLED);
        }
        Unit unit = unit(line);
        Row row = unit.rows().get(line.number() - unit.rows().get(0).line().number());
        if (row.kept() != null) {
            return new Outcome(null, row.kept());
        }
        Paragraph paragraph = unit.paragraphs().get(line.number());
        Reason refusal = refusal(unit.style(), paragraph);
        if (refusal != null) {
            return new Outcome(null, refusal);
        }
        Edit edit = rewrap(unit, paragraph);
        return edit == null ? new Outcome(null, Reason.UNBREAKABLE) : new Outcome(edit, null);
    }

    /**
     * The comment a line belongs to, read once for all its lines.
     *
     * @param line a long line without code
     *
     * @return the comment
     */
    private Unit unit(Layout.Line line) {
        int at = line.insideToken() ? line.start() : line.start() + line.indentation().length();
        Token token = layout.model().tokenAt(at);
        if (token.kind() == TokenKind.DOC_COMMENT || token.kind() == TokenKind.BLOCK_COMMENT) {
            return units.computeIfAbsent(token.start(), start -> traditional(token));
        }
        // Invariant: LongLines asks only about long lines without code outside text blocks. The lexer gives each
        // Markdown documentation line a token of its own, so such a line starts inside a block comment, or holds a
        // comment after its indentation, which is not a block comment here.
        assert lineComment(line) != null : "A long line without code is a comment line";
        Layout.Line first = line;
        while (first.number() > 1 && continues(layout.line(first.number() - 1), first)) {
            first = layout.line(first.number() - 1);
        }
        Layout.Line start = first;
        return units.computeIfAbsent(start.start(), offset -> lineRun(start));
    }

    /**
     * The line comment that fills a line after its indentation.
     *
     * @param line the line
     *
     * @return the comment, or {@code null} when the line has code, or no line comment of its own
     */
    private Token lineComment(Layout.Line line) {
        if (line.insideToken() || line.hasCode() || line.isBlank(layout.text())) {
            return null;
        }
        Token token = layout.model().tokenAt(line.start() + line.indentation().length());
        boolean comment = token.kind() == TokenKind.LINE_COMMENT || token.kind() == TokenKind.MARKDOWN_COMMENT;
        return comment ? token : null;
    }

    /**
     * Whether a line comment belongs to the run of the line after it: the same kind, indentation, and marker.
     *
     * @param earlier the line before
     * @param later a line of the run
     *
     * @return whether the earlier line belongs to the same run
     */
    private boolean continues(Layout.Line earlier, Layout.Line later) {
        Token before = lineComment(earlier);
        Token after = lineComment(later);
        return (
            before != null && after != null && before.kind() == after.kind()
            && earlier.indentation().equals(later.indentation()) && slashes(before.text()) == slashes(after.text())
        );
    }

    /**
     * The number of slashes that begin a line comment.
     *
     * @param text the comment's text
     *
     * @return the count
     */
    private static int slashes(String text) {
        int count = 0;
        while (count < text.length() && text.charAt(count) == '/') {
            count++;
        }
        return count;
    }

    /**
     * Reads a run of line comments that starts at a line.
     *
     * @param first the run's first line
     *
     * @return the run
     */
    private Unit lineRun(Layout.Line first) {
        Token head = lineComment(first);
        boolean markdown = head.kind() == TokenKind.MARKDOWN_COMMENT && layout.model().sourceLevel() >= 23;
        int leader = slashes(head.text());
        List<Layout.Line> lines = new ArrayList<>();
        List<String> prefixes = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        Layout.Line line = first;
        while (true) {
            String comment = lineComment(line).text();
            String rest = comment.substring(leader);
            String text = rest.strip();
            lines.add(line);
            prefixes.add(line.indentation() + comment.substring(0, leader) + rest.substring(0, rest.indexOf(text)));
            texts.add(text);
            if (line.number() == layout.lines().size() || !continues(line, layout.line(line.number() + 1))) {
                break;
            }
            line = layout.line(line.number() + 1);
        }
        return divide(markdown ? Style.MARKDOWN : Style.LINE, null, lines, prefixes, texts, new Reason[lines.size()]);
    }

    /**
     * Reads a block or documentation comment. Its first and last lines, with the comment's markers, are kept, and so
     * is a line whose margin javadoc-shape would change first.
     *
     * @param token the comment
     *
     * @return the comment's lines and paragraphs
     */
    private Unit traditional(Token token) {
        String text = layout.text();
        Style style = token.kind() == TokenKind.DOC_COMMENT ? Style.DOC : Style.BLOCK;
        Layout.Line first = layout.lineOf(token.start());
        Layout.Line last = layout.lineOf(token.end() - 1);
        String margin = first.indentation() + " *";
        List<Layout.Line> lines = new ArrayList<>();
        List<String> prefixes = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        Reason[] kept = new Reason[last.number() - first.number() + 1];
        for (int n = first.number(); n <= last.number(); n++) {
            Layout.Line line = layout.line(n);
            lines.add(line);
            if (n == first.number() || n == last.number()) {
                int from = n == first.number() ? token.start() + 2 : line.start();
                int to = n == last.number() ? token.end() - 2 : line.contentEnd();
                prefixes.add("");
                texts.add(text.substring(from, to).strip());
                kept[n - first.number()] = marker(token, line, first, last);
                continue;
            }
            String rest = text.substring(line.start() + line.indentation().length(), line.contentEnd());
            // A line between the first and the last cannot start with the closing marker, so a star is a margin.
            String leader = rest.startsWith("*") ? "*" : "";
            String body = rest.substring(leader.length());
            String content = body.strip();
            boolean shaped = (line.indentation() + leader).equals(margin) && body.startsWith(" ");
            if (style == Style.DOC && !content.isEmpty() && !shaped) {
                kept[n - first.number()] = Reason.MARGIN;
            }
            prefixes.add(line.indentation() + leader + body.substring(0, body.indexOf(content)));
            texts.add(content);
        }
        return divide(style, token, lines, prefixes, texts, kept);
    }

    /**
     * Why the first or last line of a block or documentation comment is kept: always, but as a paragraph separator
     * when it holds only the comment's marker.
     *
     * @param token
     *     the comment
     *
     * @param line
     *     the first or last line
     *
     * @param first
     *     the comment's first line
     *
     * @param last
     *     the comment's last line
     *
     * @return
     *     {@link Reason#UNBREAKABLE} for a line that holds only the marker, or {@link Reason#MARGIN} for one that also
     *     holds text or code, or the whole comment
     */
    private Reason marker(Token token, Layout.Line line, Layout.Line first, Layout.Line last) {
        String text = layout.text();
        boolean opener = line.number() == first.number();
        boolean closer = line.number() == last.number();
        int from = opener ? token.start() + 2 : line.start();
        int to = closer ? token.end() - 2 : line.contentEnd();
        boolean alone = (
            opener != closer && text.substring(from, to).replace("*", "").isBlank()
            && (!opener || token.start() == line.start() + line.indentation().length())
            && (!closer || text.substring(token.end(), line.contentEnd()).isBlank())
        );
        return alone ? Reason.UNBREAKABLE : Reason.MARGIN;
    }

    /**
     * Classifies a comment's lines and divides them into paragraphs.
     *
     * @param style the kind of comment
     * @param token the comment token, or {@code null} for a run of line comments
     * @param lines the comment's lines
     * @param prefixes each line's text before the comment's text
     * @param texts each line's comment text
     * @param kept each line's reason to be kept found so far, or {@code null}
     *
     * @return the comment
     */
    private Unit divide(
        Style style, Token token, List<Layout.Line> lines, List<String> prefixes, List<String> texts, Reason[] kept
    ) {
        int base = Integer.MAX_VALUE;
        for (int i = 0; i < lines.size(); i++) {
            if (kept[i] == null && !texts.get(i).isEmpty()) {
                base = Math.min(base, pad(prefixes.get(i)));
            }
        }
        Classifier classifier = new Classifier(style, base);
        List<Row> rows = new ArrayList<>();
        Map<Integer, Paragraph> paragraphs = new HashMap<>();
        Paragraph open = null;
        for (int i = 0; i < lines.size(); i++) {
            Row row = classifier.row(lines.get(i), prefixes.get(i), texts.get(i), kept[i]);
            rows.add(row);
            if (row.kept() != null) {
                open = null;
                continue;
            }
            if (row.starts() || open == null || !joins(open, row)) {
                open = new Paragraph(row);
            } else {
                open.rows.add(row);
                open.continuation = row.prefix();
            }
            paragraphs.put(row.line().number(), open);
            open = row.breaks() ? null : open;
        }
        return new Unit(style, token, rows, paragraphs);
    }

    /**
     * Whether a line continues an open paragraph: its prefix is the paragraph's continuation prefix or, for the second
     * line, the first line's, or a wider one after a list item or tag.
     *
     * @param paragraph the open paragraph
     * @param row the line
     *
     * @return whether the line continues it
     */
    private boolean joins(Paragraph paragraph, Row row) {
        if (paragraph.continuation != null) {
            return paragraph.continuation.equals(row.prefix());
        }
        Row first = paragraph.rows.get(0);
        return first.prefix().equals(row.prefix()) || first.starts() && columns(row.prefix()) > columns(first.prefix());
    }

    /**
     * Decides each line's part in its comment's paragraphs, tracking the sections that span lines.
     */
    private final class Classifier {

        private final Style style;
        private final int base;
        private boolean preformatted;
        private boolean table;
        private boolean fence;
        private boolean tags;
        private Reason inlineTag;

        /**
         * Whether the previous line is prose, which a more deeply indented Markdown line continues rather than
         * starting indented code.
         */
        private boolean prose;

        /**
         * Starts at a comment's first line.
         *
         * @param style the kind of comment
         * @param base the narrowest margin of the comment's text lines after the comment marker
         */
        Classifier(Style style, int base) {
            this.style = style;
            this.base = base;
        }

        /**
         * Classifies the next line.
         *
         * @param line the line
         * @param prefix the text before the comment's text
         * @param text the comment's text
         * @param kept a reason to keep the line found already, or {@code null}
         *
         * @return the line
         */
        Row row(Layout.Line line, String prefix, String text, Reason kept) {
            Reason section = spanning(text);
            Reason reason = kept != null ? kept : section;
            if (reason == null && text.isEmpty()) {
                reason = Reason.UNBREAKABLE;
            }
            Row row = reason != null ? new Row(line, prefix, text, null, reason, false, false, null) : switch (style) {
                case DOC -> html(line, prefix, text);
                case MARKDOWN -> markdown(line, prefix, text);
                case BLOCK, LINE -> plain(line, prefix, text);
            };
            prose = row.kept() == null;
            return row;
        }

        /**
         * The reason to keep a line inside, or opening or closing, a section that spans lines: preformatted HTML, an
         * HTML table, a Markdown fence, or an inline tag; or a line of traditional documentation's block tags.
         *
         * @param text the line's text
         *
         * @return the reason, or {@code null} when the line is outside such a section
         */
        private Reason spanning(String text) {
            Reason before = inlineTag;
            inlineTag = openInlineTag(text, inlineTag);
            Reason reason = before != null ? before : inlineTag;
            if (style == Style.DOC) {
                String lower = text.toLowerCase(Locale.ROOT);
                boolean code = preformatted || lower.contains("<pre");
                boolean structure = table || lower.contains("<table");
                preformatted = toggles(lower, "<pre", "</pre>", preformatted);
                table = toggles(lower, "<table", "</table>", table);
                tags |= BLOCK_TAG.matcher(text).find();
                if (reason == null && (code || structure)) {
                    reason = code ? Reason.CODE : Reason.STRUCTURE;
                }
                return reason == null && tags ? Reason.BLOCK_TAGS : reason;
            }
            if (style == Style.MARKDOWN) {
                boolean fenceLine = text.startsWith("```") || text.startsWith("~~~");
                boolean code = fence || fenceLine;
                fence ^= fenceLine;
                return reason == null && code ? Reason.CODE : reason;
            }
            return reason;
        }

        /**
         * Classifies a line of a traditional documentation comment.
         *
         * @param line the line
         * @param prefix the text before the comment's text
         * @param text the comment's text
         *
         * @return the line
         */
        private Row html(Layout.Line line, String prefix, String text) {
            boolean breaks = HTML_BREAK.matcher(text).find();
            Matcher block = HTML_BLOCK.matcher(text);
            if (!block.find()) {
                return prose(line, prefix, text, false, breaks, null);
            }
            if (ONLY_TAGS.matcher(text).matches()) {
                return new Row(line, prefix, text, null, Reason.UNBREAKABLE, false, false, null);
            }
            boolean paragraph = (
                block.group(1).isEmpty()
                && PARAGRAPHS.contains(block.group(2).toLowerCase(Locale.ROOT))
            );
            return (
                paragraph ? prose(line, prefix, text, true, breaks, prefix)
                : new Row(line, prefix, text, null, Reason.STRUCTURE, false, false, null)
            );
        }

        /**
         * Classifies a line of Markdown documentation.
         *
         * @param line the line
         * @param prefix the text before the comment's text
         * @param text the comment's text
         *
         * @return the line
         */
        private Row markdown(Layout.Line line, String prefix, String text) {
            if (pad(prefix) - base >= 4 && !prose) {
                return new Row(line, prefix, text, null, Reason.CODE, false, false, null);
            }
            if (MARKDOWN_STRUCTURE.matcher(text).find()) {
                return new Row(line, prefix, text, null, Reason.STRUCTURE, false, false, null);
            }
            if (THEMATIC_BREAK.matcher(text).matches()) {
                return new Row(line, prefix, text, null, Reason.UNBREAKABLE, false, false, null);
            }
            String raw = layout.text().substring(line.start(), line.contentEnd());
            boolean breaks = raw.endsWith("  ") || raw.endsWith("\\");
            return (
                text.startsWith("@")
                ? prose(line, prefix, text, true, breaks, null)
                : item(line, prefix, text, breaks)
            );
        }

        /**
         * Classifies a line of a block comment or a run of line comments.
         *
         * @param line the line
         * @param prefix the text before the comment's text
         * @param text the comment's text
         *
         * @return the line
         */
        private Row plain(Layout.Line line, String prefix, String text) {
            if (pad(prefix) - base >= 4 || text.startsWith("$ ")) {
                return new Row(line, prefix, text, null, Reason.CODE, false, false, null);
            }
            if (DECORATION.matcher(text).matches() || ALIGNED.matcher(text).find() || text.startsWith("|")) {
                return new Row(line, prefix, text, null, Reason.STRUCTURE, false, false, null);
            }
            return item(line, prefix, text, false);
        }

        /**
         * Classifies a line that may begin a list item, whose continuation lines align with the item's text.
         *
         * @param line the line
         * @param prefix the text before the comment's text
         * @param text the comment's text
         * @param breaks whether the line ends with an explicit line break
         *
         * @return the line
         */
        private Row item(Layout.Line line, String prefix, String text, boolean breaks) {
            Matcher marker = LIST_ITEM.matcher(text);
            boolean item = marker.find();
            return prose(line, prefix, text, item, breaks, item ? prefix + " ".repeat(marker.end()) : null);
        }

        /**
         * A line of prose, or one kept as written when its markup is not closed on the line.
         *
         * @param line the line
         * @param prefix the text before the comment's text
         * @param text the comment's text
         * @param starts whether the line begins a paragraph of its own
         * @param breaks whether the line ends its paragraph
         * @param hanging the prefix of the lines that continue the paragraph the line starts, or {@code null}
         *
         * @return the line
         */
        private Row prose(
            Layout.Line line, String prefix, String text, boolean starts, boolean breaks, String hanging
        ) {
            List<Word> words = words(style, text);
            return (
                words == null ? new Row(line, prefix, text, null, Reason.STRUCTURE, false, false, null)
                : new Row(line, prefix, text, words, null, starts, breaks, hanging)
            );
        }
    }

    /**
     * Whether a section that a start and an end tag delimit is open after a line, which can open and close it.
     *
     * @param lower the line's text in lower case
     * @param open the start tag, without its closing bracket
     * @param close the end tag
     * @param inside whether the section is open before the line
     *
     * @return whether it is open after the line
     */
    private static boolean toggles(String lower, String open, String close, boolean inside) {
        boolean result = inside;
        int at = 0;
        int next = lower.indexOf(result ? close : open, at);
        while (next >= 0) {
            result = !result;
            at = next + 1;
            next = lower.indexOf(result ? close : open, at);
        }
        return result;
    }

    /**
     * The inline tag open at the end of a line, which keeps the lines it spans as written.
     *
     * @param text
     *     the line's text
     *
     * @param open
     *     the reason of the tag open before the line, or {@code null}
     *
     * @return
     *     {@link Reason#CODE} for an open {@code code}, {@code literal}, or {@code snippet} tag,
     *     {@link Reason#STRUCTURE} for another open tag, or {@code null}
     */
    private static Reason openInlineTag(String text, Reason open) {
        int depth = open == null ? 0 : 1;
        Reason reason = open;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{' && (depth > 0 || text.startsWith("{@", i))) {
                reason = depth == 0 ? codeTag(text, i + 2) : reason;
                depth++;
            } else if (c == '}' && depth > 0) {
                depth--;
            }
        }
        return depth > 0 ? reason : null;
    }

    /**
     * The reason to keep an inline tag whose name starts at an offset, when it spans lines.
     *
     * @param text the line's text
     * @param name the offset of the tag's name
     *
     * @return {@link Reason#CODE} for {@code code}, {@code literal}, and {@code snippet}, or {@link Reason#STRUCTURE}
     */
    private static Reason codeTag(String text, int name) {
        boolean code = (
            text.startsWith("code", name) || text.startsWith("literal", name) || text.startsWith("snippet", name)
        );
        return code ? Reason.CODE : Reason.STRUCTURE;
    }

    /**
     * Why a paragraph is kept as written, or {@code null} when it may be rewrapped.
     *
     * @param style the kind of comment
     * @param paragraph the paragraph
     *
     * @return the reason, or {@code null}
     */
    private Reason refusal(Style style, Paragraph paragraph) {
        StringBuilder raw = new StringBuilder();
        StringBuilder judged = new StringBuilder();
        boolean documentation = style == Style.DOC || style == Style.MARKDOWN;
        for (Row row : paragraph.rows) {
            raw.append(row.text()).append('\n');
            judged.append(documentation ? MARKUP.matcher(row.text()).replaceAll("markup") : row.text()).append('\n');
        }
        String text = raw.toString();
        if (text.contains("\\u")) {
            return Reason.ESCAPES;
        }
        if (DIRECTIVE.matcher(text).find()) {
            return Reason.DIRECTIVE;
        }
        if (CommentedCode.is(judged.toString())) {
            return Reason.COMMENTED_OUT_CODE;
        }
        boolean automatic = !documentation && mode == Configuration.CommentReflow.AUTO;
        return automatic && !readsAsProse(text) ? Reason.NOT_PROSE : null;
    }

    /**
     * Whether a plain comment's text reads as prose: at least three words, and at least two words in three plain words
     * of letters rather than identifiers, numbers, calls, or operators.
     *
     * @param text the paragraph's text
     *
     * @return whether automatic reflow may rewrap it
     */
    private static boolean readsAsProse(String text) {
        String[] tokens = text.strip().split("\\s+");
        int words = 0;
        for (String token : tokens) {
            words += PROSE_WORD.matcher(token).matches() ? 1 : 0;
        }
        return words >= 3 && 3 * words >= 2 * tokens.length;
    }

    /**
     * The edit that rewraps a paragraph from its first long line that a rewrap changes, or {@code null} when no long
     * line can be rewrapped.
     *
     * @param unit the comment
     * @param paragraph the paragraph
     *
     * @return the edit, or {@code null}
     */
    private Edit rewrap(Unit unit, Paragraph paragraph) {
        for (int first = 0; first < paragraph.rows.size(); first++) {
            Edit edit = layout.length(paragraph.rows.get(first).line()) > max ? rewrap(unit, paragraph, first) : null;
            if (edit != null) {
                return edit;
            }
        }
        return null;
    }

    /**
     * The edit that rewraps a paragraph from one of its long lines on, or {@code null} when that changes nothing or
     * leaves words that cannot be separated beyond the limit.
     *
     * @param unit the comment
     * @param paragraph the paragraph
     * @param first the index of the long line
     *
     * @return the edit, or {@code null}
     */
    private Edit rewrap(Unit unit, Paragraph paragraph, int first) {
        List<Row> rows = paragraph.rows;
        String continuation = continuation(unit, paragraph);
        List<String> lines = new ArrayList<>();
        List<Word> carried = List.of();
        int next = first;
        boolean carry;
        do {
            Row row = rows.get(next);
            List<Word> words = new ArrayList<>(carried);
            for (Word word : row.words()) {
                words.add(words.size() == carried.size() && !carried.isEmpty() ? new Word(word.text(), " ") : word);
            }
            List<List<Word>> filled = fill(unit.style(), row.prefix(), continuation, words);
            next++;
            carry = filled.size() > 1 && next < rows.size() && midPhrase(row.text());
            int emitted = carry ? filled.size() - 1 : filled.size();
            for (int i = 0; i < emitted; i++) {
                String line = render(i == 0 ? row.prefix() : continuation, filled.get(i));
                if (columns(line) > max && filled.get(i).size() > 1) {
                    return null;
                }
                lines.add(line);
            }
            carried = filled.get(filled.size() - 1);
        } while (carry);
        Row start = rows.get(first);
        Row end = rows.get(next - 1);
        if (end.breaks()) {
            // The spaces that end a Markdown line are its explicit line break, so the last line keeps them.
            String raw = layout.text().substring(end.line().start(), end.line().contentEnd());
            lines.add(lines.remove(lines.size() - 1) + raw.substring(raw.stripTrailing().length()));
        }
        String own = layout.text().substring(start.line().contentEnd(), start.line().end());
        String replacement = String.join(own.isEmpty() ? fileTerminator : own, lines);
        if (replacement.equals(layout.text().substring(start.line().start(), end.line().contentEnd()))) {
            return null;
        }
        Token token = unit.token();
        if (token == null) {
            return new Edit(start.line().start(), end.line().contentEnd(), replacement);
        }
        String text = layout.text();
        return new Edit(
            token.start(),
            token.end(),

            text.substring(token.start(), start.line().start()) + replacement
            + text.substring(end.line().contentEnd(), token.end())
        );
    }

    /**
     * The prefix of the lines a rewrap adds to a paragraph: its continuation lines' prefix; for a paragraph of one line,
     * the hanging prefix of a list item, the tag continuation of the comment's other Markdown tags, one indentation
     * unit for a Markdown tag, or the line's own prefix.
     *
     * @param unit the comment
     * @param paragraph the paragraph
     *
     * @return the prefix
     */
    private String continuation(Unit unit, Paragraph paragraph) {
        Row first = paragraph.rows.get(0);
        if (paragraph.continuation != null || first.hanging() != null) {
            return paragraph.continuation != null ? paragraph.continuation : first.hanging();
        }
        if (unit.style() != Style.MARKDOWN || !first.text().startsWith("@")) {
            return first.prefix();
        }
        for (Row row : unit.rows()) {
            Paragraph other = unit.paragraphs().get(row.line().number());
            if (other != null && other.continuation != null && other.rows.get(0) == row && row.text().startsWith("@")) {
                int extra = columns(other.continuation) - columns(row.prefix());
                return first.prefix() + " ".repeat(extra);
            }
        }
        return first.prefix() + " ".repeat(layout.config().unitWidth());
    }

    /**
     * Whether a line ends in the middle of a phrase, after a letter or a digit, so that the words it no longer holds
     * read on with the next line.
     *
     * @param text the line's text
     *
     * @return whether the line ends without punctuation
     */
    private static boolean midPhrase(String text) {
        return Character.isLetterOrDigit(text.charAt(text.length() - 1));
    }

    /**
     * Fills lines with words, each as full as the limit allows. A word that would change the comment's structure at
     * the start of a line takes the words before it that cannot begin a line either, and the one before them, to the
     * next line, or stays on its line when no earlier word of the line can begin the next.
     *
     * @param style the kind of comment
     * @param prefix the first line's prefix
     * @param continuation the prefix of the lines after it
     * @param words the words
     *
     * @return the lines' words
     */
    private List<List<Word>> fill(Style style, String prefix, String continuation, List<Word> words) {
        List<List<Word>> lines = new ArrayList<>();
        List<Word> current = new ArrayList<>(List.of(words.get(0)));
        for (Word word : words.subList(1, words.size())) {
            List<Word> wider = new ArrayList<>(current);
            wider.add(word);
            if (columns(render(lines.isEmpty() ? prefix : continuation, wider)) <= max) {
                current = wider;
                continue;
            }
            int split = current.size();
            while (split > 0 && !startsLine(style, wider.get(split).text())) {
                split--;
            }
            if (split > 0) {
                lines.add(List.copyOf(wider.subList(0, split)));
                current = new ArrayList<>(wider.subList(split, wider.size()));
            } else {
                current = wider;
            }
        }
        lines.add(current);
        return lines;
    }

    /**
     * Whether a word may begin a line without changing the comment's structure: not a block tag in documentation, nor
     * a Markdown heading, quote, list marker, fence, or underline.
     *
     * @param style the kind of comment
     * @param word the word
     *
     * @return whether a line may begin with it
     */
    private static boolean startsLine(Style style, String word) {
        return switch (style) {
            case DOC -> !word.startsWith("@");
            case MARKDOWN -> !MARKDOWN_LINE_START.matcher(word).find();
            case BLOCK, LINE -> true;
        };
    }

    /**
     * A line of words after a prefix, with the whitespace between them as written.
     *
     * @param prefix the prefix
     * @param words the words
     *
     * @return the line
     */
    private static String render(String prefix, List<Word> words) {
        StringBuilder line = new StringBuilder(prefix).append(words.get(0).text());
        for (Word word : words.subList(1, words.size())) {
            line.append(word.space()).append(word.text());
        }
        return line.toString();
    }

    /**
     * A line's words, keeping inline tags, HTML tags, and Markdown code spans and links whole.
     *
     * @param style the kind of comment
     * @param text the line's text, which starts and ends with a word
     *
     * @return the words, or {@code null} when markup is not closed on the line
     */
    private static List<Word> words(Style style, String text) {
        boolean markup = style == Style.DOC || style == Style.MARKDOWN;
        List<Word> words = new ArrayList<>();
        int at = 0;
        while (at < text.length()) {
            int space = at;
            while (Character.isWhitespace(text.charAt(at))) {
                at++;
            }
            int start = at;
            while (at < text.length() && !Character.isWhitespace(text.charAt(at))) {
                at = markup ? atomEnd(style, text, at) : at + 1;
                if (at < 0) {
                    return null;
                }
            }
            words.add(new Word(text.substring(start, at), text.substring(space, start)));
        }
        return words;
    }

    /**
     * The end of the unit of markup that starts at an offset, or of its one character.
     *
     * @param style the kind of documentation
     * @param text the line's text
     * @param at the offset
     *
     * @return the offset after the unit, or -1 when the line does not close it
     */
    private static int atomEnd(Style style, String text, int at) {
        char c = text.charAt(at);
        if (text.startsWith("{@", at)) {
            return closing(text, at, '{', '}');
        }
        if (c == '<') {
            int end = text.indexOf('>', at);
            return end < 0 ? -1 : end + 1;
        }
        if (style == Style.MARKDOWN && c == '`') {
            int run = at;
            while (run < text.length() && text.charAt(run) == '`') {
                run++;
            }
            int end = text.indexOf(text.substring(at, run), run);
            return end < 0 ? -1 : end + run - at;
        }
        if (style == Style.MARKDOWN && c == '[') {
            int end = closing(text, at, '[', ']');
            boolean target = end > 0 && end < text.length() && (text.charAt(end) == '(' || text.charAt(end) == '[');
            return target ? closing(text, end, text.charAt(end), text.charAt(end) == '(' ? ')' : ']') : end;
        }
        return at + 1;
    }

    /**
     * The offset after the bracket that closes the one at an offset, counting nested pairs.
     *
     * @param text the line's text
     * @param at the opening bracket's offset
     * @param open the opening bracket
     * @param close the closing bracket
     *
     * @return the offset after the closing bracket, or -1 when the line does not close it
     */
    private static int closing(String text, int at, char open, char close) {
        int depth = 0;
        for (int i = at; i < text.length(); i++) {
            char c = text.charAt(i);
            depth += c == open ? 1 : c == close ? -1 : 0;
            if (depth == 0) {
                return i + 1;
            }
        }
        return -1;
    }

    /**
     * The width of the whitespace that ends a line's prefix: its margin after the comment marker.
     *
     * @param prefix the text before the comment's text
     *
     * @return the number of characters of trailing whitespace
     */
    private static int pad(String prefix) {
        return prefix.length() - prefix.stripTrailing().length();
    }

    /**
     * The width of a text at the start of a line, with tabs expanded as for line length.
     *
     * @param text the text
     *
     * @return the width in columns
     */
    private int columns(String text) {
        int width = 0;
        int tab = layout.config().tabWidth();
        for (int i = 0; i < text.length(); i++) {
            width = text.charAt(i) == '\t' ? (width / tab + 1) * tab : width + 1;
        }
        return width;
    }
}
