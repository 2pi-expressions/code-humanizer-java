// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import java.util.Map;

/**
 * Why each rule exists and how to satisfy it. A finding says what is wrong where; its explanation says why that
 * matters and what to do, so that a person or an agent that reads it fixes this case and writes the next code right.
 */
public final class Explanations {

    /**
     * The explanation of a rule.
     *
     * @param rationale why the rule exists: what a reader gains when the code follows it
     * @param fix what to do about a finding, in words that apply without the tool
     */
    public record Explanation(String rationale, String fix) {
    }

    /**
     * The explanation of a rule that has none recorded, which a test keeps from happening for the standard rules.
     */
    private static final Explanation UNKNOWN = new Explanation(
        "No explanation is recorded for this rule.",
        "Read the rule's specification."
    );

    /**
     * The explanation of each rule, by identifier. A test requires an explanation for every rule.
     */
    private static final Map<String, Explanation> BY_RULE = Map.ofEntries(
        entry(
            "whitespace-required",

            "Spaces around operators, after commas, and between keywords and what follows separate the parts of a" +
            " statement, so each reads as a unit.",

            "Insert one space at the reported place."
        ),
        entry(
            "whitespace-forbidden",

            "Some tokens belong to what is next to them, such as a name and its '(', a '.' and its operands, or a" +
            " unary operator and its operand; a space would split what reads as one thing.",

            "Remove the spaces at the reported place."
        ),
        entry(
            "trailing-whitespace",
            "Spaces at the end of a line are invisible, so they make changes that a diff shows but no reader sees.",
            "Delete the spaces and tabs that end the line."
        ),
        entry(
            "line-comment-space",

            "A comment that touches the code, or whose text touches its slashes, is hard to tell apart from the code" +
            " and harder to read.",

            "Put one space before a '//' that follows code, and one after every '//'."
        ),
        entry(
            "indentation-characters",
            "Mixing spaces and tabs makes indentation depend on each reader's tab width.",
            "Indent with the configured unit only: spaces, or tabs."
        ),
        entry(
            "case-placement",
            "A 'case' at the same depth as its 'switch' hides that it belongs to the switch's block.",
            "Indent each 'case' one unit deeper than its 'switch', and its statements one unit deeper than the 'case'."
        ),
        entry(
            "opening-marker-line",

            "When a block's content spans lines, its opening marker ends a line and its closing marker begins one, so" +
            " the content stands between them as a unit, and an edit inside cannot be mistaken for code outside.",

            "Break the line right after the opening marker, put the content on lines of its own, one unit deeper, and" +
            " begin a line with the closing marker. Keep content that fits on one line together on that line."
        ),
        entry(
            "closing-marker-line",

            "When an opening marker ends its line, the closing marker beginning a line shows where the block ends, at" +
            " the indentation where it began.",

            "Break the line before the closing marker and indent it like the line that opens the block."
        ),
        entry(
            "block-indentation",
            "Indentation shows nesting: content one unit deeper than the line that opens its block reads as inside it.",
            "Indent the line one unit deeper than the line that opens its block."
        ),
        entry(
            "closing-marker-indentation",
            "A closing marker at the indentation of its opening line shows which block it ends.",
            "Indent the closing marker like the line that holds the opening marker."
        ),
        entry(
            "continuation-indentation",

            "A line that continues a statement is indented more than the statement's first line, so that it is not" +
            " read as a statement of its own.",

            "Indent the line by the configured continuation indentation beyond its statement's first line."
        ),
        entry(
            "vertical-separation",
            "Code that follows a block's closing line must not look like part of the block.",

            "Keep code after the closing marker on its own line, or join it to the closing marker as the guideline" +
            " allows."
        ),
        entry(
            "blank-line-indentation",

            "A blank line indented as code in its place would be keeps a block's lines aligned when code is added" +
            " there.",

            "Indent the blank line like the next line of code, or leave it empty when blank lines are configured empty."
        ),
        entry(
            "blank-line-run",
            "One blank line separates sections; more spread the code without saying more.",
            "Remove the extra blank lines."
        ),
        entry(
            "member-separation",
            "A blank line sets off a documented member and separates ordinary members when either spans lines.",
            "Insert a blank line before the member's leading comments and Javadoc when a sibling precedes it."
        ),
        entry(
            "markers-close-together",
            "Blocks opened on one line close together on one line, so their closing markers mirror their opening ones.",
            "Close the blocks opened together on one line, or open them on separate lines."
        ),
        entry(
            "continuation-keyword",

            "'else', 'catch', 'finally', and the 'while' of a 'do' continue a statement; at the start of a line they" +
            " read as a new one, and an edit can separate them from it.",

            "Put the keyword on the line where the part before it ends, after its closing brace."
        ),
        entry(
            "operator-line",

            "An operator at the start of a line shows that the line continues an expression, and an operand added at" +
            " the end adds a line without changing the last one; at the end of a line, it is easily overlooked.",

            "Break the line before the operator, not after it, so that the next line begins with it. An assignment's" +
            " '=' may still end a line. With string reflow enabled, a '+' may join aligned quoted fragments at the" +
            " end of a line."
        ),
        entry(
            "opening-delimiter",
            "An opening brace on the line of the code that introduces it shows what it opens.",
            "Join the brace to the end of the line before it."
        ),
        entry(
            "type-list-end",

            "A type list spread over lines, such as 'implements', ends without a marker; a brace on its own line," +
            " aligned with the keyword, keeps the body's first line apart from the types.",

            "Put the body's opening brace on a line of its own, aligned with the list's keyword."
        ),
        entry(
            "multiline-body-braces",
            "A body that spans lines without braces invites an edit that adds a statement outside it unnoticed.",
            "Enclose the body in braces."
        ),
        entry(
            "list-element-line",

            "When a list spans lines, one element per line makes each element visible and each change a change of one" +
            " line.",

            "Put each element, the first one too, on a line of its own, each separator at the end of its line."
        ),
        entry(
            "key-value-pairs",

            "The arguments of a call such as Map.of, and the elements of a list that end in literal keys each" +
            " followed by its value, alternate keys and values; a pair on each line, the values aligned, reads as a" +
            " table, where one element per line would hide which value belongs to which key.",

            "Put each element before the pairs on a line of its own, and each key and its value on a line of their" +
            " own, with spaces after the key's comma so that the values start in one column after the longest key;" +
            " when every value is a number, align the numbers on their decimal points, or on the right for integers." +
            " If such a line would not fit, put each key and each value on a line of its own, the value one unit" +
            " deeper than its key; with key-value-alignment preferred, first try the pairs without the extra spaces."
        ),
        entry(
            "return-parentheses",

            "A return expression that continues on lines of its own reads as continuation lines that are easily taken" +
            " for statements; between 'return (' and ');' it reads as the content of a block, like a condition.",

            "Wrap the whole return expression in parentheses: end the first line with 'return (', put the expression" +
            " on the lines after it, one unit deeper, and begin the last line with ');'."
        ),
        entry(
            "trailing-comma",

            "A comma after the last element of a multi-line array initializer or enum constant list lets an element" +
            " be added or moved without changing the line of another; the project may forbid it instead.",

            "With trailing commas required, the default, end the last element with a comma when the list's closing" +
            " marker begins its line; with them forbidden, remove the comma after the last element."
        ),
        entry(
            "assignment-parentheses",

            "An assigned value that continues on lines of its own reads as continuation lines that are easily taken" +
            " for statements; between '= (' and ');' it reads as the content of a block.",

            "Wrap the whole assigned value in parentheses: end the first line with '= (', put the value on the lines" +
            " after it, one unit deeper, and begin the last line with ');'."
        ),
        entry(
            "numeric-alignment",
            "Numbers aligned in columns read as a table.",
            "Align the numbers on their decimal points, or on the right for integers."
        ),
        entry(
            "statement-per-line",
            "One statement, member, or import per line makes each visible and each change a change of one line.",
            "Put each statement on a line of its own."
        ),
        entry(
            "line-length",
            "Lines that fit the limit can be read without scrolling or wrapping, side by side and in reviews.",

            "Open enclosing blocks first. Split an expression at its outermost, lowest-precedence operator before" +
            " opening delimiters inside its operands. Keep a literal with the next term of equal precedence when they" +
            " fit together. Move a comment that alone makes the line too long to the line before. Set" +
            " string-literal-reflow to auto for prose or on for all supported constant strings. Rewrap comment prose" +
            " between words; comment-reflow lets repair do it."
        ),
        entry(
            "modifier-order",
            "Modifiers in the customary order of the Java Language Specification read the same everywhere.",

            "Order the modifiers: public, protected, private, abstract, default, static, final, sealed, non-sealed," +
            " transient, volatile, synchronized, native, strictfp."
        ),
        entry(
            "annotation-line",

            "An annotation spread across lines shares no line with other code, so that the code is not hidden after" +
            " it.",

            "Put the annotation's first and last lines on lines of their own."
        ),
        entry(
            "single-declaration",
            "One variable per declaration gives each its own line, type, and comment.",
            "Declare each variable in a declaration of its own."
        ),
        entry(
            "array-type-style",

            "Array brackets belong to the type, as in 'String[] args': the type reads in one place, not split around" +
            " the name.",

            "Move the brackets from the name to the type; split a declaration whose variables differ in dimensions."
        ),
        entry(
            "top-level-type-name",
            "A file named after its type is found where expected.",
            "Move the type to a file of its own, named after it."
        ),
        entry(
            "star-import",
            "Explicit imports say where each name comes from, and do not change meaning when a library adds a class.",
            "Replace the star import with an import of each name the file uses."
        ),
        entry(
            "import-order",
            "Imports in one fixed order are found quickly and do not cause merge conflicts.",
            "Put static imports first and the others after one blank line, each block in ASCII order of names."
        ),
        entry(
            "import-separation",
            "A blank line separates the file's dependencies from its first type.",
            "Insert a blank line before the first type and any documentation, comments, or annotations that lead it."
        ),
        entry(
            "overloads-together",
            "Overloads are one operation in several forms; read together, their differences show.",
            "Move the overloads next to each other, with nothing else between them."
        ),
        entry(
            "empty-block",
            "An empty block is either a mistake or a decision; a comment says which.",
            "Write a comment in the block that says why it is empty, or remove the block."
        ),
        entry(
            "literal-control-character",
            "A control character in a literal is invisible and easily lost or changed.",
            "Write the character as an escape sequence, such as '\\t' or '\\u0007'."
        ),
        entry(
            "long-suffix",
            "A lower-case 'l' looks like the digit '1'.",
            "Write the suffix of a long literal as 'L'."
        ),
        entry(
            "stray-semicolon",
            "A semicolon that ends nothing suggests a statement that is not there.",
            "Remove the semicolon."
        ),
        entry(
            "final-newline",
            "Whether a file ends with a line terminator is a project choice that tools rely on.",
            "Add or remove the final line terminator as configured."
        ),
        entry(
            "javadoc-form",
            "One form of documentation comment throughout a code base reads the same everywhere; the project chose it.",
            "Convert the comment to the configured form: '/** */' with HTML, or '///' lines with Markdown."
        ),
        entry(
            "javadoc-shape",
            "Matching indentation shows which declaration a documentation comment belongs to.",

            "Align documentation with its declaration or opening annotation. For a block comment, put '/**' and '*/'" +
            " on lines of their own and align the interior asterisks with the closing asterisk."
        ),
        entry(
            "javadoc-block-tag-layout",
            "Consistent tag layout makes signatures and descriptions easy to scan.",

            "In compact layout keep each tag on one line and separate groups of different tag names. In expanded" +
            " layout put the signature on its own line, indent its description by one unit, and separate tags with a" +
            " blank line."
        ),
        entry(
            "javadoc-tags",
            "A documented declaration documents all its inputs and failures, so that a caller need not read the code.",

            "Add the missing tag to the documentation comment, with a description: '@param name what it is', '@param" +
            " <T> what it stands for', or '@throws Type when it is thrown'."
        )
    );

    /**
     * Why a long comment line is not rewrapped, a line-length finding's explanation when the comment's text stays as
     * written, by topic. A test requires an explanation for every reason.
     */
    private static final Map<String, Explanation> BY_TOPIC = Map.ofEntries(
        comment(
            "off",

            "Rewrap the comment's prose by hand at spaces between words, keeping its markers and margin, or set" +
            " comment-reflow to auto or on so that repair rewraps it."
        ),
        comment(
            "code",

            "Shorten the code example, or move it into a checked source that the comment refers to: <pre> sections," +
            " {@code} and {@snippet} tags spanning lines, Markdown fences, indented code, and shell commands keep" +
            " their layout."
        ),
        comment(
            "commented-out-code",

            "Delete the commented-out code, or restore it as code; comment reflow never rewraps text that reads as" +
            " Java."
        ),
        comment(
            "block-tags",

            "Let javadoc-block-tag-layout lay out the block tags. Where it keeps a tag as written, put the" +
            " description on lines of its own under the tag's signature and wrap it by hand."
        ),
        comment(
            "structure",

            "Shorten the line by hand: its line breaks carry structure, such as a table, a heading, aligned columns," +
            " a block quote, or HTML or Markdown markup."
        ),
        comment(
            "not-prose",

            "Rewrap the comment by hand, or set comment-reflow to on to rewrap comments that the automatic mode does" +
            " not recognize as prose."
        ),
        comment(
            "unbreakable",

            "Shorten the text, or move the word, URL, inline tag, or HTML element that is too long to a line of its" +
            " own; no break between words makes the line fit."
        ),
        comment(
            "margin",

            "Put the comment's opening and closing markers on lines of their own and give its lines one margin," +
            " which javadoc-shape does for documentation; repair can then rewrap the text."
        ),
        comment(
            "directive",
            "Shorten the comment by hand: a tool reads the directive it holds, so repair keeps its lines as written."
        ),
        comment(
            "escapes",
            "Write the characters themselves instead of Unicode escapes, or rewrap the comment by hand."
        )
    );

    /**
     * Not instantiable: static members only.
     */
    private Explanations() {
        // Static members only.
    }

    /**
     * The explanation of a rule.
     *
     * @param rule a rule's identifier
     *
     * @return its explanation, or a placeholder for an unknown rule
     */
    public static Explanation of(String rule) {
        return BY_RULE.getOrDefault(rule, UNKNOWN);
    }

    /**
     * The explanation of a finding: its topic's, when it has one that is recorded, or its rule's.
     *
     * @param finding the finding
     *
     * @return the explanation
     */
    public static Explanation of(Finding finding) {
        Explanation topic = finding.topic() == null ? null : BY_TOPIC.get(finding.topic());
        return topic != null ? topic : of(finding.rule());
    }

    /**
     * Whether a finding's topic has an explanation.
     *
     * @param topic the topic, such as {@code line-length.comment-code}
     *
     * @return whether one is recorded
     */
    public static boolean hasTopic(String topic) {
        return BY_TOPIC.containsKey(topic);
    }

    /**
     * Whether a rule has an explanation.
     *
     * @param rule a rule's identifier
     *
     * @return whether one is recorded
     */
    public static boolean has(String rule) {
        return BY_RULE.containsKey(rule);
    }

    /**
     * An entry of the map of explanations.
     *
     * @param rule the rule's identifier
     * @param rationale why the rule exists
     * @param fix what to do about a finding
     *
     * @return the entry
     */
    private static Map.Entry<String, Explanation> entry(String rule, String rationale, String fix) {
        return Map.entry(rule, new Explanation(rationale, fix));
    }

    /**
     * An entry of the map of explanations for a long comment line that is not rewrapped, with the rationale of the
     * line-length rule.
     *
     * @param reason the reason's name in the topic
     * @param fix what to do about such a line
     *
     * @return the entry
     */
    private static Map.Entry<String, Explanation> comment(String reason, String fix) {
        return Map.entry("line-length.comment-" + reason, new Explanation(BY_RULE.get("line-length").rationale(), fix));
    }
}
