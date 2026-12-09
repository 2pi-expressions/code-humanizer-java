// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.Tree;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The rules of slice E3: continuation keywords (guideline 9) and opening delimiters (guideline 10).
 */
public final class Continuations {

    /**
     * A continuation keyword never begins a line (guideline 9).
     */
    public static final String KEYWORD = "continuation-keyword";

    /**
     * An opening delimiter ends the line of what it opens, when they may not begin a line (guideline 10).
     */
    public static final String DELIMITER = "opening-delimiter";

    /**
     * After a type list that spans lines, the body's opening brace begins a line, aligned with the list's keyword.
     */
    public static final String LIST_END = "type-list-end";

    /**
     * The keywords that continue the statement before them; with the {@code while} of a {@code do}, the continuation
     * keywords of guideline 9.
     */
    private static final Set<String> KEYWORDS = Set.of("else", "catch", "finally");

    /**
     * Types whose direct initializer blocks start at their static keyword on accepted source.
     */
    private static final Set<Tree.Kind> STATIC_INITIALIZER_TYPES = Set.of(
        Tree.Kind.INTERFACE, Tree.Kind.RECORD, Tree.Kind.ANNOTATION_TYPE
    );

    /**
     * Not instantiable: static members only.
     */
    private Continuations() {
        // Static members only.
    }

    /**
     * The three rules, in order.
     *
     * @return the rules
     */
    public static List<Rule> rules() {
        return List.of(
            rule(KEYWORD, Continuations::keywords),
            rule(DELIMITER, Continuations::delimiters),
            rule(LIST_END, Continuations::listEnds)
        );
    }

    /**
     * A continuation keyword that begins a line is joined to the closing brace before it. After a statement that is
     * not a block, the finding is not repaired here: the statement is multi-line, so its bodies need braces, and the
     * braces repair places the keyword after the new closing brace.
     *
     * @param layout the file's layout
     */
    private static List<Violation> keywords(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Token token : layout.significant()) {
            if (!isContinuationKeyword(token) || !layout.startsLine(token)) {
                continue;
            }
            Token previous = layout.previous(token);
            String message = "'" + token.value() + "' continues the statement before it, so it does not begin a line";
            Edit join = previous.value().equals("}") ? join(layout, previous, token) : null;
            violations.add(
                join == null
                ? Violation.unrepairable(layout, KEYWORD, token.start(), token.end(), message)
                : Violation.repairable(layout, KEYWORD, token.start(), token.end(), message, List.of(join))
            );
        }
        return violations;
    }

    /**
     * Whether a token is a continuation keyword: {@code else}, {@code catch}, {@code finally}, or the {@code while}
     * that ends a {@code do}.
     *
     * @param token a token
     *
     * @return whether it is one
     */
    private static boolean isContinuationKeyword(Token token) {
        if (token.role() != Role.KEYWORD) {
            return false;
        }
        return KEYWORDS.contains(token.value()) || token.value().equals(
            "while"
        ) && token.owner().kind() == Tree.Kind.DO_WHILE_LOOP;
    }

    /**
     * An opening <code>{</code> that begins a line is joined to the line of the code before it, when the
     * configuration avoids such braces for its kind: the brace of a body, or of an array initializer. A brace that
     * begins an element of a list stays, such as a row of a multidimensional array initializer, and so does one after
     * another opening delimiter whose closing delimiter ends on the same line as its own. A comment between the brace
     * and the code before it leaves the brace where it is, reported.
     *
     * @param layout the file's layout
     */
    private static List<Violation> delimiters(Layout layout) {
        Configuration config = layout.config();
        if (
            config.bodyBraceOwnLine() != Configuration.OwnLine.AVOIDED
            && config.initializerBraceOwnLine() != Configuration.OwnLine.AVOIDED
        ) {
            return List.of();
        }
        List<Violation> violations = new ArrayList<>();
        Set<Token> listEnds = spreadTypeListBraces(layout).keySet();
        for (Token token : layout.significant()) {
            if (!token.value().equals("{")) {
                continue;
            }
            // Defensive decision: A grammar variant must not make the rule join an unverified opener.
            if (token.role() != Role.OPEN) {
                // Unreachable defensive path: The gap grammar reserves the left brace for opening punctuation.
                continue;
            }
            if (!layout.startsLine(token) || listEnds.contains(token)) {
                continue;
            }
            boolean initializer = token.owner().kind() == Tree.Kind.NEW_ARRAY;
            if (
                (
                    initializer ? config.initializerBraceOwnLine() : config.bodyBraceOwnLine()
                ) != Configuration.OwnLine.AVOIDED
            ) {
                continue;
            }
            Token previous = layout.previous(token);
            // Defensive decision: Leave an unintroduced opener in place if the source grammar changes.
            if (previous == null) {
                // Unreachable defensive path: An accepted brace follows an introducer or starts a nested block.
                continue;
            }
            if (beginsElement(token, previous) || beginsStatement(token)) {
                continue;
            }
            Layout.Block before = layout.opened(previous);
            if (before != null && before.closeLine() == layout.opened(token).closeLine()) {
                continue;
            }
            String message = "'{' ends the line of the code that introduces it";
            Edit join = join(layout, previous, token);
            violations.add(
                join == null
                ? Violation.unrepairable(layout, DELIMITER, token.start(), token.end(), message)
                : Violation.repairable(layout, DELIMITER, token.start(), token.end(), message, List.of(join))
            );
        }
        return violations;
    }

    /**
     * A type list without delimiters, such as the types after {@code implements} or {@code throws}, acts as a block
     * whose end marker takes no space. When the list spans lines, so that its keyword is not on the line where its last
     * type ends, that invisible marker stands at the start of the next line, aligned with the keyword, and the body's
     * opening brace continues it, as a brace continues the line of a closing parenthesis:
     * <pre>
     * class Parser
     * implements
     *     Closeable,
     *     Iterable&lt;Token&gt;
     * {
     * </pre>
     * The brace keeps the body's first line apart from the types, which have the same indentation. This applies
     * whether opening braces on their own line are allowed or avoided. Repair breaks the line before the brace.
     *
     * @param layout the file's layout
     */
    private static List<Violation> listEnds(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Map.Entry<Token, Token> entry : spreadTypeListBraces(layout).entrySet()) {
            Token brace = entry.getKey();
            if (layout.startsLine(brace)) {
                continue;
            }
            Token previous = layout.previous(brace);
            String message = (
                "'{' begins its own line after a type list that spans lines, aligned with '" + entry.getValue().value()
                + "'"
            );
            Edit edit = breakBefore(layout, previous, brace, layout.lineOf(entry.getValue()).indentation());
            violations.add(
                edit == null
                ? Violation.unrepairable(layout, LIST_END, brace.start(), brace.end(), message)
                : Violation.repairable(layout, LIST_END, brace.start(), brace.end(), message, List.of(edit))
            );
        }
        return violations;
    }

    /**
     * The body braces that follow a type list spanning lines, each with the keyword of its list, in order.
     *
     * @param layout the file's layout
     */
    static Map<Token, Token> spreadTypeListBraces(Layout layout) {
        Map<Token, Token> braces = new LinkedHashMap<>();
        for (Lists.ListOf list : Lists.lists(layout)) {
            Token keyword = list.opener();
            if (list.block() != null || keyword.role() != Role.KEYWORD) {
                continue;
            }
            // Defensive decision: An empty clause cannot locate its body opener.
            if (list.elements().isEmpty()) {
                // Unreachable defensive path: Lists.typeList returns before building a list for an empty clause.
                continue;
            }
            Token last = list.elements().get(list.elements().size() - 1)[1];
            Token brace = layout.next(last);
            // Defensive decision: A truncated clause cannot anchor a body brace.
            if (brace == null) {
                // Unreachable defensive path: The grammar requires syntax after every written type clause.
                continue;
            }
            if (!brace.value().equals("{")) {
                continue;
            }
            // Defensive decision: Leave a left brace that does not open a pair untouched.
            if (brace.role() != Role.OPEN) {
                // Unreachable defensive path: The written left-brace token has the opening role.
                continue;
            }
            if (layout.lineOf(keyword).number() != layout.lineOf(last).number()) {
                braces.put(brace, keyword);
            }
        }
        return braces;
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
     * Whether a brace begins a statement or member of its own, which no code before it introduces: a block that is a
     * statement of a block or a {@code case}, or an initializer of a class.
     *
     * @param brace the brace
     */
    private static boolean beginsStatement(Token brace) {
        Element block = brace.owner();
        if (block.kind() != Tree.Kind.BLOCK || block.start() != brace.start()) {
            return false;
        }
        // Invariant: Spans.nest parents every block. An orphan would need to decline statement classification.
        assert block.parent() != null : "A written block has an enclosing element";
        Tree.Kind parent = block.parent().kind();
        if (
            parent == Tree.Kind.BLOCK || parent == Tree.Kind.CASE || parent == Tree.Kind.CLASS
            || parent == Tree.Kind.ENUM
        ) {
            return true;
        }
        // Defensive decision: Preserve a future initializer spelling in these type bodies.
        if (STATIC_INITIALIZER_TYPES.contains(parent)) {
            // Unreachable defensive path: Any accepted direct initializer here starts at static, before the brace.
            return true;
        }
        return false;
    }

    /**
     * Whether a brace begins an element of a list: an array initializer after the opening marker of a list or after a
     * comma, as the rows of a multidimensional array initializer and the arguments of an annotation are.
     *
     * @param brace the brace
     * @param previous the token before
     */
    private static boolean beginsElement(Token brace, Token previous) {
        if (brace.owner().kind() != Tree.Kind.NEW_ARRAY) {
            return false;
        }
        if (previous.value().equals(",")) {
            return true;
        }
        if (previous.role() != Role.OPEN) {
            return false;
        }
        // Defensive decision: Only these openers can directly contain an initializer.
        if (!previous.value().equals("{") && !previous.value().equals("(")) {
            // Unreachable defensive path: Brackets and angle delimiters do not admit a bare array initializer.
            return false;
        }
        return true;
    }

    /**
     * One space instead of the line break between two tokens, or {@code null} when a comment lies between them.
     *
     * @param layout the file's layout
     * @param previous the token before
     * @param token the token
     */
    private static Edit join(Layout layout, Token previous, Token token) {
        for (int k = previous.index() + 1; k < token.index(); k++) {
            if (layout.model().tokens().get(k).kind().isComment()) {
                return null;
            }
        }
        return new Edit(previous.end(), token.start(), " ");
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
