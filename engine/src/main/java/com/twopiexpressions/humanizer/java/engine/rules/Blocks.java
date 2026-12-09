// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * The block layout rules of slice E2: guidelines 1, 2, 3, 6, and 7, vertical separation, and case placement.
 */
public final class Blocks {

    /**
     * Indentation uses the configured unit only (guideline 7).
     */
    public static final String CHARACTERS = "indentation-characters";

    /**
     * A case label starts its line in a multi-line switch.
     */
    public static final String CASE = "case-placement";

    /**
     * A closing marker whose opening marker ends its line starts a line (guideline 2).
     */
    public static final String CLOSING_LINE = "closing-marker-line";

    /**
     * A block whose content spans lines opens at the end of its line (guideline 2).
     */
    public static final String OPENING_LINE = "opening-marker-line";

    /**
     * The content of a block is indented one unit deeper than its opening line (guideline 1).
     */
    public static final String BLOCK = "block-indentation";

    /**
     * A closing marker has its opening line's indentation (guideline 2).
     */
    public static final String CLOSING = "closing-marker-indentation";

    /**
     * A continuation line has the continuation indentation (configuration, guideline 6).
     */
    public static final String CONTINUATION = "continuation-indentation";

    /**
     * A multi-line paragraph is separated from its neighbors (the Java guide).
     */
    public static final String SEPARATION = "vertical-separation";

    /**
     * A blank line is indented as a line of code in its place would be, or empty, as configured.
     */
    public static final String BLANK = "blank-line-indentation";

    /**
     * No more blank lines follow each other than the configuration allows: one by default.
     */
    public static final String BLANK_RUN = "blank-line-run";

    /**
     * A blank line separates documented members and ordinary members that span lines from their siblings.
     */
    public static final String MEMBERS = "member-separation";

    /**
     * Blocks opened together close together, and a line closes blocks of at most one other line (guideline 3).
     */
    public static final String TOGETHER = "markers-close-together";

    /**
     * Not instantiable: static members only.
     */
    private Blocks() {
        // Static members only.
    }

    /**
     * The rules, in order: line breaks first, then indentation, then what depends on both.
     *
     * @return the rules
     */
    public static List<Rule> rules() {
        return List.of(
            rule(CHARACTERS, Blocks::characters),
            rule(CASE, Blocks::casePlacement),
            rule(OPENING_LINE, Blocks::openingLine),
            rule(CLOSING_LINE, Blocks::closingLine),
            rule("indentation", Blocks::indentation),
            rule(BLANK_RUN, Blocks::blankRuns),
            rule(BLANK, Blocks::blankLines),
            rule(SEPARATION, Blocks::separation),
            rule(MEMBERS, Blocks::memberSeparation),
            rule(TOGETHER, Blocks::together)
        );
    }

    /**
     * Indentation uses the configured unit only (guideline 7): spaces with a unit of spaces, and tabs, then spaces for
     * alignment only, with a unit of tabs. Repair rewrites the indentation with the same width.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> characters(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        boolean tab = layout.config().indent().tab();
        for (Layout.Line line : layout.lines()) {
            String indentation = line.indentation();
            if (
                line.insideToken() || indentation.isEmpty() || line.start() + indentation.length() == line.contentEnd()
            ) {
                continue;
            }
            boolean wrong = tab ? indentation.replaceFirst("^\t*", "").contains("\t") : indentation.contains("\t");
            if (wrong) {
                String replacement = layout.indentation(layout.width(indentation));
                violations.add(Violation.repairable(
                    layout,
                    CHARACTERS,
                    line.start(),
                    line.start() + indentation.length(),
                    "Indentation uses " + (tab ? "tabs, then spaces only for alignment" : "spaces only"),
                    List.of(new Edit(line.start(), line.start() + indentation.length(), replacement))
                ));
            }
        }
        return violations;
    }

    /**
     * In a {@code switch} whose braces are on different lines, each {@code case} starts a line, so that the cases read
     * as the switch's content. Repair breaks the line before the {@code case}.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> casePlacement(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Layout.Block block : layout.blocks()) {
            Token token = block.open();
            Tree.Kind kind = token.owner().kind();
            if (
                !token.value().equals("{") || kind != Tree.Kind.SWITCH && kind != Tree.Kind.SWITCH_EXPRESSION
                || !block.multiline()
            ) {
                continue;
            }
            for (Element child : token.owner().children()) {
                if (child.kind() != Tree.Kind.CASE) {
                    continue;
                }
                Token first = layout.model().firstToken(child.tree());
                if (layout.startsLine(first)) {
                    continue;
                }
                Token previous = layout.previous(first);
                Edit edit = breakBefore(
                    layout,
                    previous,
                    first,
                    layout.indentation(
                        layout.width(layout.line(block.openLine()).indentation())
                        + layout.config().unitWidth()
                    )
                );
                violations.add(
                    edit == null
                    ? Violation.unrepairable(layout, CASE, first.start(), first.end(), "A case label starts its line")
                    : Violation.repairable(
                        layout, CASE, first.start(), first.end(), "A case label starts its line", List.of(edit)
                    )
                );
            }
        }
        return violations;
    }

    /**
     * A block whose content spans lines opens at the end of its line: its opening marker is the last code on that
     * line, so that its content is in one of three forms: on one line with both markers, on one line of its own between
     * the markers' lines, or spread over lines of its own between them. Several blocks opened on one line count as one
     * when they close together (guideline 3), so the marker that opens the innermost of them ends the line, as in
     * <code>run(() -&gt; {</code>. A text block's opening delimiter, which always ends its line, counts as such a
     * marker. Repair breaks the line after the innermost opening marker, before a comment that follows it, if any; the
     * closing marker then starts a line by {@link #CLOSING_LINE}.
     *
     * @param layout the file's layout
     */
    private static List<Violation> openingLine(Layout layout) {
        Map<Integer, Layout.Block> innermost = new TreeMap<>();
        for (Layout.Block block : layout.blocks()) {
            if (!block.multiline()) {
                continue;
            }
            // Layout supplies blocks in opening-token order, so the last opener on a line is the innermost.
            innermost.put(block.openLine(), block);
        }
        List<Violation> violations = new ArrayList<>();
        for (Layout.Block block : innermost.values()) {
            Layout.Line line = layout.line(block.openLine());
            Token last = line.last();
            if (last == block.open() || isTextBlock(last)) {
                continue;
            }
            Token open = block.open();
            String message = (
                "The content of '" + open.value() + "' spans lines, so '" + open.value() + "' ends its line"
            );
            String indentation = layout.indentation(layout.width(line.indentation()) + layout.config().unitWidth());
            List<Token> tokens = layout.model().tokens();
            int k = open.index() + 1;
            while (tokens.get(k).kind() == TokenKind.WHITESPACE) {
                k++;
            }
            Token after = tokens.get(k);
            Edit edit = (
                after.kind() == TokenKind.LINE_TERMINATOR || after.kind() == TokenKind.LINE_COMMENT
                ? null
                : new Edit(open.end(), after.start(), layout.model().lineTerminatorAt(open.start()) + indentation)
            );
            violations.add(
                edit == null
                ? Violation.unrepairable(layout, OPENING_LINE, open.start(), open.end(), message)
                : Violation.repairable(layout, OPENING_LINE, open.start(), open.end(), message, List.of(edit))
            );
        }
        return violations;
    }

    /**
     * Whether a token is a text block, whose opening delimiter always ends its line and so counts as an opening marker.
     *
     * @param token a token
     *
     * @return whether it is a text block
     */
    private static boolean isTextBlock(Token token) {
        return token.isTextBlock();
    }

    /**
     * When an opening marker ends its line, its closing marker begins a line (guideline 2). Repair breaks the line
     * before the marker, at the opening line's indentation; a comment before the marker leaves it reported.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> closingLine(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Layout.Block block : layout.blocks()) {
            if (!block.multiline() || layout.line(block.openLine()).last() != block.open()) {
                continue;
            }
            Token close = block.close();
            if (layout.startsLine(close)) {
                continue;
            }
            Token previous = layout.previous(close);
            Edit edit = breakBefore(layout, previous, close, layout.line(block.openLine()).indentation());
            String message = (
                "'" + close.value() + "' starts a line, because its '" + block.open().value() + "' ends one"
            );
            violations.add(
                edit == null
                ? Violation.unrepairable(layout, CLOSING_LINE, close.start(), close.end(), message)
                : Violation.repairable(layout, CLOSING_LINE, close.start(), close.end(), message, List.of(edit))
            );
        }
        return violations;
    }

    /**
     * A line break with indentation between two tokens, or {@code null} when a comment lies between them.
     *
     * @param layout the file's layout
     * @param previous the token before
     * @param token the token
     * @param indentation the indentation to give the new line
     */
    private static Edit breakBefore(Layout layout, Token previous, Token token, String indentation) {
        for (int k = previous.index() + 1; k < token.index(); k++) {
            if (layout.model().tokens().get(k).kind().isComment()) {
                return null;
            }
        }
        return new Edit(previous.end(), token.start(), layout.model().lineTerminatorAt(previous.start()) + indentation);
    }

    /**
     * A blank line holds the indentation a line of code in its place would have: that of the next line that is not
     * blank, or one unit more when that line begins with a closing marker, because a line in the blank line's place
     * would be the block's content. With empty blank lines configured, a blank line holds nothing. The last line of a
     * file, after its final line terminator, is not a blank line.
     *
     * @param layout the file's layout
     */
    private static List<Violation> blankLines(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        boolean indented = layout.config().blankLines() == Configuration.BlankLines.INDENTED;
        Indentation analysis = indented ? new Indentation(layout) : null;
        List<Layout.Line> lines = layout.lines();
        String text = layout.text();
        int nextWidth = 0;
        boolean nextClosing = false;
        List<Violation> found = new ArrayList<>();
        for (int i = lines.size() - 1; i >= 0; i--) {
            Layout.Line line = lines.get(i);
            if (line.insideToken() || !line.isBlank(text)) {
                if (indented) {
                    nextWidth = analysis.target[line.number()];
                    nextClosing = line.hasCode() && line.first().role() == Role.CLOSE && line.codeStarts();
                }
                continue;
            }
            if (line.end() == line.contentEnd()) {
                continue;
            }
            String wanted = indented ? layout.indentation(
                nextWidth + (nextClosing ? layout.config().unitWidth() : 0)
            ) : "";
            String current = text.substring(line.start(), line.contentEnd());
            if (!current.equals(wanted)) {
                String message = (
                    indented
                    ? "A blank line is indented as a line of code in its place would be"
                    : "A blank line holds no spaces or tabs"
                );
                found.add(Violation.repairable(
                    layout,
                    BLANK,
                    line.start(),
                    line.contentEnd(),
                    message,
                    List.of(new Edit(line.start(), line.contentEnd(), wanted))
                ));
            }
        }
        for (int i = found.size() - 1; i >= 0; i--) {
            violations.add(found.get(i));
        }
        return violations;
    }

    /**
     * No more blank lines follow each other than the configuration allows, one by default, so that a blank line
     * separates sections and two never do. Blank lines inside comments and text blocks belong to them and are not
     * counted. Repair removes the blank lines after the allowed ones.
     *
     * @param layout the file's layout
     */
    private static List<Violation> blankRuns(Layout layout) {
        int max = layout.config().maxBlankLines();
        List<Layout.Line> lines = layout.lines();
        String text = layout.text();
        List<Violation> violations = new ArrayList<>();
        int i = 0;
        while (i < lines.size()) {
            int j = i;
            while (j < lines.size() && isCountedBlank(lines.get(j), text)) {
                j++;
            }
            if (j - i > max) {
                Layout.Line firstExtra = lines.get(i + max);
                Layout.Line last = lines.get(j - 1);
                String message = (
                    max == 1
                    ? "A blank line does not follow another"
                    : "No more than " + max + " blank lines follow each other"
                );
                violations.add(Violation.repairable(
                    layout,
                    BLANK_RUN,
                    firstExtra.start(),
                    last.end(),
                    message,
                    List.of(new Edit(firstExtra.start(), last.end(), ""))
                ));
            }
            i = Math.max(j, i + 1);
        }
        return violations;
    }

    /**
     * Whether a line counts toward a run of blank lines: blank, outside comments and text blocks, and ended by a line
     * terminator, so that the empty text after a file's last terminator is not a blank line.
     *
     * @param line the line
     * @param text the file's text
     *
     * @return whether it counts
     */
    private static boolean isCountedBlank(Layout.Line line, String text) {
        return !line.insideToken() && line.isBlank(text) && line.end() > line.contentEnd();
    }

    /**
     * Consecutive ordinary members are separated when either spans lines. A documented member starts a new group
     * even among enum constants. Repair inserts the blank line before the member and its leading comments.
     *
     * @param layout the file's layout
     */
    private static List<Violation> memberSeparation(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        collectMembers(layout, layout.model().root(), violations);
        return violations;
    }

    /**
     * Collects the member-separation findings of a type and of the types inside it.
     *
     * @param layout the file's layout
     * @param element the element to look in
     * @param violations the violations to add to
     */
    private static void collectMembers(Layout layout, Element element, List<Violation> violations) {
        if (element.tree() instanceof ClassTree type) {
            int bodyStart = (
                element.tokens().stream().filter(token -> token.role() == Role.OPEN && token.value().equals("{"))
                .mapToInt(Token::end).findFirst().orElse(element.start())
            );
            int previousEnd = 0;
            boolean previousMultiline = false;
            boolean previousConstant = false;
            for (Tree member : type.getMembers()) {
                Element child = layout.model().element(member);
                // Defensive decision: Skip an unpositioned compiler member if a parser starts supplying one.
                if (child == null) {
                    // Unreachable defensive path: javac lists only written, positioned members at parse time.
                    continue;
                }
                if (child.start() < bodyStart) {
                    continue;
                }
                boolean constant = isEnumConstant(layout, member, type);
                Token first = layout.model().firstToken(member);
                Token last = layout.model().lastToken(member);
                Token lead = leadingComment(layout, first);
                Token doc = Javadoc.docComment(layout.model(), first);
                boolean documented = (
                    doc != null && (doc.kind() != TokenKind.MARKDOWN_COMMENT || layout.model().sourceLevel() >= 23)
                    && startsWithOnlyIndentation(layout, doc)
                );
                if (documented && doc.start() < lead.start()) {
                    lead = leadingComment(layout, doc);
                }
                Layout.Line leadLine = layout.lineOf(lead);
                int firstLine = leadLine.number();
                int lastLine = layout.lineOf(last).number();
                boolean multiline = firstLine != lastLine;
                boolean separate = (
                    documented || !previousConstant && !constant && (previousMultiline || multiline)
                );
                if (
                    previousEnd > 0 && firstLine > previousEnd && separate && startsWithOnlyIndentation(layout, lead)
                    && !blankBetween(layout, previousEnd, firstLine)
                ) {
                    violations.add(Violation.repairable(
                        layout,
                        MEMBERS,
                        first.start(),
                        first.end(),
                        (
                            documented
                            ? "A blank line separates a documented member from its preceding sibling"
                            : "A blank line separates members when either spans lines"
                        ),
                        List.of(Edit.insert(leadLine.start(), layout.model().lineTerminatorAt(leadLine.start())))
                    ));
                }
                previousEnd = lastLine;
                previousMultiline = multiline;
                previousConstant = constant;
            }
        }
        for (Element child : element.children()) {
            collectMembers(layout, child, violations);
        }
    }

    /**
     * Whether a member is an enum constant, whose javac type has no source span.
     *
     * @param layout the file's layout
     * @param member the member
     * @param type the enum
     *
     * @return whether it is a constant
     */
    private static boolean isEnumConstant(Layout layout, Tree member, ClassTree type) {
        return (
            type.getKind() == Tree.Kind.ENUM && member instanceof VariableTree variable
            && variable.getInitializer() instanceof NewClassTree && layout.model().element(variable.getType()) == null
        );
    }

    /**
     * Whether a token, including a comment, begins its line after indentation alone.
     *
     * @param layout the file's layout
     * @param token the token
     *
     * @return whether the token can have a blank line inserted before its line
     */
    private static boolean startsWithOnlyIndentation(Layout layout, Token token) {
        Layout.Line line = layout.lineOf(token);
        return !line.insideToken() && line.start() + line.indentation().length() == token.start();
    }

    /**
     * The first comment of the comments that lead a token: those on the lines just before it, with no blank line or
     * code between. A comment that trails code on its line belongs to that code, so it ends the walk.
     *
     * @param layout the file's layout
     * @param first the first token
     */
    static Token leadingComment(Layout layout, Token first) {
        Token lead = first;
        boolean lineEnded = false;
        for (int k = first.index() - 1; k >= 0; k--) {
            Token token = layout.model().tokens().get(k);
            if (token.kind() == TokenKind.WHITESPACE) {
                continue;
            }
            if (token.kind() == TokenKind.LINE_TERMINATOR) {
                if (lineEnded) {
                    break;
                }
                lineEnded = true;
                continue;
            }
            if (
                !token.kind().isComment() || layout.text().substring(token.start(), token.end()).contains("@formatter:")
            ) {
                break;
            }
            Token before = layout.model().previousSignificant(token);
            if (before != null && layout.lineOf(before) == layout.lineOf(token)) {
                break;
            }
            lead = token;
            lineEnded = false;
        }
        return lead;
    }

    /**
     * Whether a blank line lies between two lines.
     *
     * @param layout the file's layout
     * @param afterLine the line before the range
     * @param beforeLine the line after the range
     *
     * @return whether a line strictly between them is blank
     */
    static boolean blankBetween(Layout layout, int afterLine, int beforeLine) {
        for (int n = afterLine + 1; n < beforeLine; n++) {
            if (isCountedBlank(layout.line(n), layout.text())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Every line with code has the indentation its kind of line expects (guidelines 1, 2, and 6), reported under the
     * rule of its kind: block-indentation, closing-marker-indentation, or continuation-indentation. Repair sets every
     * line's indentation from the targets that {@link Indentation} computes top-down, in one pass.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> indentation(Layout layout) {
        Indentation analysis = new Indentation(layout);
        List<Violation> violations = new ArrayList<>();
        for (Layout.Line line : layout.lines()) {
            int n = line.number();
            if (!analysis.wrong(n)) {
                continue;
            }
            String rule;
            String message;
            switch (analysis.kinds[n]) {
                case UNIT_START:
                    rule = BLOCK;
                    message = "The line is indented " + analysis.actual[
                        n
                    ] + " columns; its block's content needs at least " + analysis.expected[
                        n
                    ];
                    break;
                case CLOSING:
                    rule = CLOSING;
                    message = "A closing marker has the indentation of the line that opens it, " + analysis.expected[
                        n
                    ] + " columns";
                    break;
                case COMMENT:
                    rule = BLOCK;
                    message = "A comment moves with the code line after it";
                    break;
                case VALUE:
                    rule = BLOCK;
                    message = (
                        "A key-value list's value on a line of its own is indented one unit deeper than its key, "
                        + analysis.expected[n] + " columns"
                    );
                    break;
                default:
                    rule = CONTINUATION;
                    message = (
                        "The line continues the line of its unit; it is indented " + analysis.actual[
                            n
                        ] + " columns instead of "
                        + analysis.expected[n]
                    );
                    break;
            }
            int end = line.start() + line.indentation().length();
            violations.add(Violation.repairable(
                layout,
                rule,
                line.start(),
                end,
                message,
                List.of(new Edit(line.start(), end, layout.indentation(analysis.target[n])))
            ));
        }
        return violations;
    }

    /**
     * With continuation indentation 0, a multi-line paragraph, a unit with continuation lines, is set apart: by a
     * blank line, or by the opening or closing line of its container, before and after it.
     *
     * @param layout the file's layout
     */
    private static List<Violation> separation(Layout layout) {
        if (layout.config().continuationUnits() != 0) {
            return List.of();
        }
        Indentation analysis = new Indentation(layout);
        Map<Token, int[]> units = new IdentityHashMap<>();
        for (Layout.Line line : layout.lines()) {
            int n = line.number();
            if (analysis.kinds[n] == Indentation.Kind.CONTINUATION) {
                Token first = analysis.unitFirsts[n];
                units.computeIfAbsent(first, k -> new int[] { layout.lineOf(k).number(), n })[1] = n;
            }
        }
        List<Violation> violations = new ArrayList<>();
        Set<Integer> before = new TreeSet<>();
        Set<Integer> after = new TreeSet<>();
        for (Map.Entry<Token, int[]> entry : units.entrySet()) {
            Token first = entry.getKey();
            int start = entry.getValue()[0];
            int last = lastLineOfUnit(layout, analysis, first, entry.getValue()[1]);
            int above = start - 1;
            while (above >= 1 && analysis.kinds[above] == Indentation.Kind.COMMENT) {
                above--;
            }
            if (above >= 1 && !separatesAbove(layout, layout.line(above))) {
                before.add(above + 1);
            }
            if (last + 1 <= layout.lines().size() && !separatesBelow(layout, layout.line(last + 1))) {
                after.add(last);
            }
        }
        for (int n : before) {
            Layout.Line line = layout.line(n);
            String terminator = layout.model().lineTerminatorAt(Math.max(0, line.start() - 1));
            violations.add(Violation.repairable(
                layout,
                SEPARATION,
                line.start(),
                line.start(),
                "A multi-line paragraph is set apart by a blank line before it",
                List.of(Edit.insert(line.start(), terminator))
            ));
        }
        for (int n : after) {
            Layout.Line line = layout.line(n);
            // Invariant: The scan queues an after-edit only with another line. Without a terminator there is no blank
            // line to copy.
            assert line.end() > line.contentEnd() : "A queued after-paragraph line has a terminator";
            String terminator = layout.text().substring(line.contentEnd(), line.end());
            violations.add(Violation.repairable(
                layout,
                SEPARATION,
                line.contentEnd(),
                line.contentEnd(),
                "A multi-line paragraph is set apart by a blank line after it",
                List.of(Edit.insert(line.end(), terminator))
            ));
        }
        violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return violations;
    }

    /**
     * The last line of a unit: the line where its last token ends, at least the last continuation line seen. A token
     * such as a text block ends on a later line than it begins, and a blank line inserted after its first line would
     * fall inside it.
     *
     * @param layout the file's layout
     * @param analysis the file's indentation analysis
     * @param first the first token
     * @param seen the last line already counted
     */
    private static int lastLineOfUnit(Layout layout, Indentation analysis, Token first, int seen) {
        Element unit = first.owner();
        // Invariant: A continuation starts in a positioned unit. The walk stops before taking the file as that unit.
        // A parentless unit would have to use its own last token without climbing.
        assert unit.parent() != null : "A continuation unit is inside the compilation unit";
        while (
            unit.parent().parent() != null && layout.model().firstToken(unit.parent().tree()) == first
        ) {
            unit = unit.parent();
        }
        int line = Math.max(seen, layout.lineOf(layout.model().lastToken(unit.tree())).number());
        while (line < layout.lines().size() && layout.line(line + 1).insideToken()) {
            line++;
        }
        return line;
    }

    /**
     * Whether the line before a paragraph sets it apart: a blank line, or a line that opens its container.
     *
     * @param layout the file's layout
     * @param line the paragraph's first line
     *
     * @return whether it is set apart above
     */
    private static boolean separatesAbove(Layout layout, Layout.Line line) {
        if (line.isBlank(layout.text()) || !line.hasCode()) {
            return line.isBlank(layout.text());
        }
        Token last = line.last();
        return last.role() == Role.OPEN || last.value().equals(":") || last.value().equals("->") || onlyMarkers(
            layout, line
        );
    }

    /**
     * Whether the line after a paragraph sets it apart: a blank line, or a line that closes its container.
     *
     * @param layout the file's layout
     * @param line the paragraph's last line
     *
     * @return whether it is set apart below
     */
    private static boolean separatesBelow(Layout layout, Layout.Line line) {
        if (line.isBlank(layout.text())) {
            return true;
        }
        return line.hasCode() && line.first().role() == Role.CLOSE;
    }

    /**
     * Whether a line holds only block markers and separators, such as <code>}</code> or <code>});</code>.
     *
     * @param layout the file's layout
     * @param line the line
     */
    private static boolean onlyMarkers(Layout layout, Layout.Line line) {
        for (Token token = line.first(); ; token = layout.next(token)) {
            // Invariant: The line has code and the paragraph follows it. A standalone scan would have to handle end of
            // input.
            assert token != null : "A marker line before a paragraph has a first and a later token";
            if (token.start() >= line.contentEnd()) {
                break;
            }
            if (
                token.role() != Role.CLOSE && token.role() != Role.OPEN && !token.value().equals(
                    ";"
                ) && !token.value().equals(
                    ","
                )
            ) {
                return false;
            }
        }
        return true;
    }

    /**
     * Guideline 3, repaired as its wording says.
     * <ul>
     *   <li>A line that closes blocks opened on more than one other line keeps the closing markers of the first such
     *   line; each later group, of the blocks opened on one line, starts a line of its own at that line's
     *   indentation.</li>
     *   <li>Blocks opened on one line that close on different lines close together when only line breaks and a
     *   trailing comma lie between their closing markers; the comma goes. Otherwise they are not opened on the same
     *   line: the line breaks after the opening marker of the outermost block that does not close with the innermost
     *   one.</li>
     * </ul>
     * A comment in the way leaves the finding unrepaired.
     *
     * @param layout the file's layout
     */
    private static List<Violation> together(Layout layout) {
        Map<Integer, List<Layout.Block>> openedOn = new TreeMap<>();
        Map<Integer, List<Layout.Block>> closedOn = new TreeMap<>();
        for (Layout.Block block : layout.blocks()) {
            if (!block.multiline()) {
                continue;
            }
            openedOn.computeIfAbsent(block.openLine(), k -> new ArrayList<>()).add(block);
            closedOn.computeIfAbsent(block.closeLine(), k -> new ArrayList<>()).add(block);
        }
        List<Violation> violations = new ArrayList<>();
        for (List<Layout.Block> closing : closedOn.values()) {
            Violation violation = closesManyLines(layout, closing);
            if (violation != null) {
                violations.add(violation);
            }
        }
        for (Map.Entry<Integer, List<Layout.Block>> entry : openedOn.entrySet()) {
            Violation violation = closesApart(layout, layout.line(entry.getKey()), entry.getValue());
            if (violation != null) {
                violations.add(violation);
            }
        }
        violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return violations;
    }

    /**
     * The first part of guideline 3: a line that closes blocks opened on more than one other line keeps the closing
     * markers of the first such line, and each later group starts a line of its own at its opening line's
     * indentation.
     *
     * @param layout the file's layout
     * @param closing the multiline blocks that close on one line
     *
     * @return the finding, or {@code null} when the blocks were opened on at most one other line
     */
    private static Violation closesManyLines(Layout layout, List<Layout.Block> closing) {
        List<Layout.Block> blocks = new ArrayList<>(closing);
        blocks.sort((a, b) -> Integer.compare(a.close().start(), b.close().start()));
        Set<Integer> lines = new TreeSet<>();
        blocks.forEach(block -> lines.add(block.openLine()));
        if (lines.size() < 2) {
            return null;
        }
        Token first = blocks.get(0).close();
        String message = (
            "A line closes blocks opened on " + lines.size() + " other lines; it may close those of at most one"
        );
        List<Edit> edits = new ArrayList<>();
        int previousOpenLine = blocks.get(0).openLine();
        for (Layout.Block block : blocks) {
            if (block.openLine() == previousOpenLine) {
                continue;
            }
            previousOpenLine = block.openLine();
            Token close = block.close();
            int at = Lists.breakAfter(layout, layout.previous(close), close);
            if (at < 0) {
                return Violation.unrepairable(layout, TOGETHER, first.start(), first.end(), message);
            }
            edits.add(
                new Edit(
                    at,
                    close.start(),
                    layout.model().lineTerminatorAt(close.start()) + layout.line(block.openLine()).indentation()
                )
            );
        }
        return Violation.repairable(layout, TOGETHER, first.start(), first.end(), message, edits);
    }

    /**
     * The second part of guideline 3: blocks opened on one line that close on different lines close together when
     * only line breaks and a trailing comma lie between their closing markers. Otherwise the line breaks after the
     * opening marker of the outermost block.
     *
     * @param layout the file's layout
     * @param line the line that opens the blocks
     * @param opening the multiline blocks opened on that line
     *
     * @return the finding, or {@code null} when the blocks close on one line
     */
    private static Violation closesApart(Layout layout, Layout.Line line, List<Layout.Block> opening) {
        List<Layout.Block> blocks = new ArrayList<>(opening);
        blocks.sort((a, b) -> Integer.compare(a.open().start(), b.open().start()));
        Set<Integer> lines = new TreeSet<>();
        blocks.forEach(block -> lines.add(block.closeLine()));
        if (lines.size() < 2) {
            return null;
        }
        String message = (
            "Blocks opened on this line close on " + lines.size() + " different lines; they close together"
        );
        Edit join = joinClosers(layout, blocks);
        if (join != null) {
            return Violation.repairable(
                layout, TOGETHER, line.last().start(), line.last().end(), message, List.of(join)
            );
        }
        // Multiline blocks opened on the same line are nested. The first closes last.
        Layout.Block outer = blocks.get(0);
        Token next = layout.next(outer.open());
        int at = Lists.breakAfter(layout, outer.open(), next);
        if (at < 0) {
            return Violation.unrepairable(layout, TOGETHER, line.last().start(), line.last().end(), message);
        }
        String indentation = layout.indentation(layout.width(line.indentation()) + layout.config().unitWidth());
        return Violation.repairable(
            layout,
            TOGETHER,
            line.last().start(),
            line.last().end(),
            message,
            List.of(new Edit(at, next.start(), layout.model().lineTerminatorAt(line.start()) + indentation))
        );
    }

    /**
     * The edit that closes two blocks opened on one line together, when nothing but line breaks, spaces, and a trailing
     * comma lies between their closing markers: the trailing comma goes, and the outer marker joins the inner one, as
     * in <code>}},</code> for <code>},</code> and <code>}</code>. {@code null} when no such pair exists.
     *
     * @param layout the file's layout
     * @param blocks the blocks, outermost first
     */
    private static Edit joinClosers(Layout layout, List<Layout.Block> blocks) {
        for (int i = blocks.size() - 1; i > 0; i--) {
            Layout.Block inner = blocks.get(i);
            Layout.Block outer = blocks.get(i - 1);
            if (inner.closeLine() == outer.closeLine()) {
                continue;
            }
            Token next = layout.next(inner.close());
            if (next.value().equals(",")) {
                next = layout.next(next);
            }
            if (next != outer.close()) {
                continue;
            }
            for (int k = inner.close().index() + 1; k < outer.close().index(); k++) {
                if (layout.model().tokens().get(k).kind().isComment()) {
                    return null;
                }
            }
            return new Edit(inner.close().end(), outer.close().start(), "");
        }
        return null;
    }

    /**
     * A rule from its identifier and its check.
     *
     * @param id the rule's identifier
     * @param check what the rule reports in a file
     *
     * @return the rule
     */
    private static Rule rule(String id, Function<Layout, List<Violation>> check) {
        return new Rule() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return check.apply(layout);
            }
        };
    }
}
