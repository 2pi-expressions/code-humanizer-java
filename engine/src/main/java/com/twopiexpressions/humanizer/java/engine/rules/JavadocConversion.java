// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts the text of documentation comments between HTML, as <code>/** *&#47;</code> comments hold it, and Markdown,
 * as {@code ///} comments hold it. Only what has a direct equivalent is converted; any other markup stays HTML, which
 * Markdown documentation comments accept. Block tags such as {@code @param} are the same in both forms.
 */
final class JavadocConversion {

    /**
     * An inline {@code {@code}} tag without braces inside.
     */
    private static final Pattern INLINE_CODE = Pattern.compile("\\{@code\\s([^{}]*)}");

    /**
     * An HTML {@code <code>} element without markup inside.
     */
    private static final Pattern CODE_ELEMENT = Pattern.compile("<code>([^<`]*)</code>");

    /**
     * An {@code <em>} or {@code <i>} element without markup inside.
     */
    private static final Pattern EMPHASIS = Pattern.compile("<(em|i)>([^<_*]+)</\\1>");

    /**
     * A {@code <b>} or {@code <strong>} element without markup inside.
     */
    private static final Pattern STRONG = Pattern.compile("<(b|strong)>([^<_*]+)</\\1>");

    /**
     * A {@code {@link}} or {@code {@linkplain}} tag: the reference, and the label if any.
     */
    private static final Pattern LINK = Pattern.compile(
        "\\{@link(?:plain)?\\s+([\\w$.#]+(?:\\([^)]*\\))?)(?:\\s+([^{}]+?))?\\s*}"
    );

    /**
     * An {@code <h2>} to {@code <h4>} heading alone on its line.
     */
    private static final Pattern HEADING = Pattern.compile("^<h([2-4])>(.*)</h\\1>$");

    /**
     * Markdown inline code.
     */
    private static final Pattern BACKTICKS = Pattern.compile("`([^`]+)`");

    /**
     * Markdown strong text.
     */
    private static final Pattern BOLD = Pattern.compile("\\*\\*([^*]+)\\*\\*");

    /**
     * Markdown emphasis with underscores, not inside a word, so that names such as {@code MAX_VALUE} stay names.
     */
    private static final Pattern ITALIC = Pattern.compile("(?<![\\w*])_([^_\\s][^_]*?)_(?!\\w)");

    /**
     * A Markdown reference link: a label with a reference, or a reference alone, which Javadoc resolves as a link.
     */
    private static final Pattern REFERENCE = Pattern.compile(
        "\\[([^\\]]+)]\\[([\\w$.#]+(?:\\([^)]*\\))?)]|\\[([\\w$.#]+(?:\\([^)]*\\))?)](?![(\\[])"
    );

    /**
     * A Markdown heading of level 2 to 4.
     */
    private static final Pattern MARKDOWN_HEADING = Pattern.compile("^(#{2,4})\\s+(.*)$");

    /**
     * Not instantiable: static members only.
     */
    private JavadocConversion() {
        // Static members only.
    }

    /**
     * The Markdown lines for the lines of an HTML documentation comment, each without its margin.
     *
     * @param lines the text of each line after its {@code *}, without the space that follows it
     *
     * @return the Markdown lines
     */
    static List<String> toMarkdown(List<String> lines) {
        List<String> out = new ArrayList<>();
        boolean pre = false;
        boolean ordered = false;
        for (String line : lines) {
            String trimmed = line.strip();
            if (pre) {
                if (trimmed.equals("</pre>") || trimmed.equals("}</pre>")) {
                    out.add("```");
                    pre = false;
                } else {
                    out.add(line);
                }
                continue;
            }
            if (trimmed.equals("<pre>") || trimmed.equals("<pre>{@code")) {
                out.add("```");
                pre = true;
                continue;
            }
            if (trimmed.equals("<ul>") || trimmed.equals("<ol>")) {
                ordered = trimmed.equals("<ol>");
                blank(out);
                continue;
            }
            if (trimmed.equals("</ul>") || trimmed.equals("</ol>")) {
                continue;
            }
            if (trimmed.startsWith("<p>") || trimmed.equals("</p>")) {
                blank(out);
                trimmed = trimmed.startsWith("<p>") ? trimmed.substring(3).strip() : "";
                if (trimmed.isEmpty()) {
                    continue;
                }
            }
            if (trimmed.startsWith("<li>")) {
                trimmed = (ordered ? "1. " : "- ") + trimmed.substring(4).replace("</li>", "").strip();
            }
            Matcher heading = HEADING.matcher(trimmed);
            if (heading.matches()) {
                blank(out);
                trimmed = "#".repeat(Integer.parseInt(heading.group(1))) + " " + heading.group(2).strip();
            }
            out.add(inlineToMarkdown(trimmed.replace("</p>", "").stripTrailing()));
        }
        return trimBlank(out);
    }

    /**
     * The HTML lines for the lines of a Markdown documentation comment, each without its {@code ///}.
     *
     * @param lines the text of each line after its {@code ///}, without the space that follows it
     *
     * @return the HTML lines
     */
    static List<String> toHtml(List<String> lines) {
        List<String> out = new ArrayList<>();
        boolean fence = false;
        String list = null;
        boolean paragraphBreak = false;
        for (String line : lines) {
            String trimmed = line.strip();
            if (fence) {
                if (trimmed.startsWith("```")) {
                    out.add("}</pre>");
                    fence = false;
                } else {
                    out.add(line);
                }
                continue;
            }
            if (trimmed.startsWith("```")) {
                list = closeList(out, list);
                out.add("<pre>{@code");
                fence = true;
                paragraphBreak = false;
                continue;
            }
            if (trimmed.isEmpty()) {
                list = closeList(out, list);
                paragraphBreak = !out.isEmpty();
                continue;
            }
            boolean item = trimmed.startsWith("- ") || trimmed.matches("\\d+\\. .*");
            if (item) {
                String kind = trimmed.startsWith("- ") ? "ul" : "ol";
                if (!kind.equals(list)) {
                    list = closeList(out, list);
                    out.add("<" + kind + ">");
                    list = kind;
                }
                out.add("<li>" + inlineToHtml(trimmed.substring(trimmed.indexOf(' ') + 1)));
                paragraphBreak = false;
                continue;
            }
            if (list != null && !line.startsWith(" ")) {
                list = closeList(out, list);
            }
            Matcher heading = MARKDOWN_HEADING.matcher(trimmed);
            if (heading.matches()) {
                int level = heading.group(1).length();
                out.add("<h" + level + ">" + inlineToHtml(heading.group(2)) + "</h" + level + ">");
                paragraphBreak = false;
                continue;
            }
            String text = inlineToHtml(trimmed);
            if (paragraphBreak) {
                out.add("");
                if (!trimmed.startsWith("@")) {
                    text = "<p>" + text;
                }
            }
            paragraphBreak = false;
            out.add(text);
        }
        closeList(out, list);
        if (fence) {
            out.add("}</pre>");
        }
        return trimBlank(out);
    }

    /**
     * Converts the inline markup of one line of HTML to Markdown.
     *
     * @param text the line
     *
     * @return the line in Markdown
     */
    private static String inlineToMarkdown(String text) {
        String result = replace(
            INLINE_CODE, text, match -> match.group(1).contains("`") ? match.group() : "`" + match.group(1) + "`"
        );
        result = replace(CODE_ELEMENT, result, match -> "`" + match.group(1) + "`");
        result = replace(EMPHASIS, result, match -> "_" + match.group(2) + "_");
        result = replace(STRONG, result, match -> "**" + match.group(2) + "**");
        return replace(
            LINK,
            result,
            match -> match.group(2) == null ? "[" + match.group(1) + "]" : "[" + match.group(2) + "][" + match.group(
                1
            ) + "]"
        );
    }

    /**
     * Converts the inline markup of one line of Markdown to HTML.
     *
     * @param text the line
     *
     * @return the line in HTML
     */
    private static String inlineToHtml(String text) {
        String result = replace(
            BACKTICKS, text, match -> balanced(match.group(1)) ? "{@code " + match.group(1) + "}" : match.group()
        );
        result = replace(BOLD, result, match -> "<b>" + match.group(1) + "</b>");
        result = replace(ITALIC, result, match -> "<em>" + match.group(1) + "</em>");
        return replace(
            REFERENCE,
            result,

            match -> match.group(3) != null
            ? "{@link " + match.group(3) + "}"
            : "{@link " + match.group(2) + " " + match.group(1) + "}"
        );
    }

    /**
     * Whether braces are balanced in text, so that it can stand inside {@code {@code}}.
     *
     * @param text the text
     *
     * @return whether they are
     */
    private static boolean balanced(String text) {
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            depth += text.charAt(i) == '{' ? 1 : text.charAt(i) == '}' ? -1 : 0;
            if (depth < 0) {
                return false;
            }
        }
        return depth == 0;
    }

    /**
     * Replaces each match of a pattern with what a function makes of it.
     *
     * @param pattern the pattern
     * @param text the text
     * @param replacement what each match becomes
     *
     * @return the text with the matches replaced
     */
    private static String replace(
        Pattern pattern, String text, java.util.function.Function<Matcher, String> replacement
    ) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement.apply(matcher)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * Adds a blank line, unless the output is empty or already ends with one.
     *
     * @param out the lines so far
     */
    private static void blank(List<String> out) {
        if (!out.isEmpty() && !out.get(out.size() - 1).isEmpty()) {
            out.add("");
        }
    }

    /**
     * Closes an open list, if any.
     *
     * @param out the lines so far
     * @param list the open list's tag name, or {@code null}
     *
     * @return {@code null}, as no list is open anymore
     */
    private static String closeList(List<String> out, String list) {
        if (list != null) {
            out.add("</" + list + ">");
        }
        return null;
    }

    /**
     * Lines without blank lines at the start and the end.
     *
     * @param lines the lines
     *
     * @return the trimmed lines
     */
    private static List<String> trimBlank(List<String> lines) {
        List<String> out = new ArrayList<>(lines);
        while (!out.isEmpty() && out.get(0).isBlank()) {
            out.remove(0);
        }
        while (!out.isEmpty() && out.get(out.size() - 1).isBlank()) {
            out.remove(out.size() - 1);
        }
        return out;
    }
}
