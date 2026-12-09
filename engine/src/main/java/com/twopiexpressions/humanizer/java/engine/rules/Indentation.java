// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.Tree;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The indentation every line should have, computed top-down so that a line's target follows the targets of the lines
 * it depends on. A line is one of:
 * <ul>
 *   <li>the start of a unit in a container: at least one unit deeper than the container's reference line (guideline 1),
 *       and as deep as the container's first unit, except in an array initializer, and for numbers that
 *       {@code numeric-alignment} or {@code key-value-pairs} aligns, whose indentation those rules decide;</li>
 *   <li>a closing marker whose opening marker ends its line: at the opening line's indentation (guideline 2);</li>
 *   <li>a continuation of a unit: exactly the continuation indentation beyond the unit's first line, and never less
 *       than the container's content (guideline 1 and the continuation option). In a block that holds a single unit
 *       between markers on lines of their own, such as a condition, the unit's first line's indentation is expected,
 *       and the continuation indentation is accepted too;</li>
 *   <li>a structural line of a unit, which the continuation indentation does not apply to: an opening delimiter on its
 *       own line, a continuation keyword, or the declaration after its annotations;</li>
 *   <li>the value of a key-value list whose keys and values each have lines of their own: exactly one unit deeper than
 *       its key's first line. The value of a key-value list whose pairs share lines is not judged where it begins a
 *       line, since {@link KeyValuePairs} moves it to its key's line;</li>
 *   <li>not judged: a line inside a multi-line token, a blank line, or a closing marker whose opening marker does not
 *       end its line.</li>
 * </ul>
 */
final class Indentation {

    /**
     * What a line is, for indentation.
     */
    enum Kind {
        /**
         * Not judged.
         */
        NONE,

        /**
         * The start of a unit: at least a minimum.
         */
        UNIT_START,

        /**
         * A closing marker: exactly its opening line's indentation.
         */
        CLOSING,

        /**
         * A continuation: exactly an expected indentation, unless aligned with the line above.
         */
        CONTINUATION,

        /**
         * A structural line of a unit: exactly the unit's first line's indentation.
         */
        STRUCTURAL,

        /**
         * A comment-only line: it moves with the code line after it.
         */
        COMMENT,

        /**
         * The value of a key-value list on a line of its own: exactly one unit deeper than its key.
         */
        VALUE,
    }

    /**
     * The owners of bodies: a brace of theirs on its own line is a structural line, indented like the unit's first
     * line.
     */
    private static final Set<Tree.Kind> BODY_OWNERS = EnumSet.of(
        Tree.Kind.BLOCK,
        Tree.Kind.CLASS,
        Tree.Kind.INTERFACE,
        Tree.Kind.ENUM,
        Tree.Kind.RECORD,
        Tree.Kind.ANNOTATION_TYPE,
        Tree.Kind.SWITCH,
        Tree.Kind.SWITCH_EXPRESSION,
        Tree.Kind.MODULE,
        Tree.Kind.NEW_ARRAY
    );

    /**
     * Declarations whose annotations normally belong to their modifiers.
     */
    private static final Set<Tree.Kind> DECLARATIONS_WITH_MODIFIERS = EnumSet.of(
        Tree.Kind.VARIABLE,
        Tree.Kind.CLASS,
        Tree.Kind.INTERFACE,
        Tree.Kind.ENUM,
        Tree.Kind.RECORD,
        Tree.Kind.ANNOTATION_TYPE
    );

    /**
     * The keywords that continue a statement and keep its first line's indentation.
     */
    private static final Set<String> CONTINUATION_KEYWORDS = Set.of("else", "catch", "finally");

    /**
     * The file's layout.
     */
    final Layout layout;

    /**
     * The containers and units of the file's lines.
     */
    final Structure structure;

    /**
     * What each line is, by line number.
     */
    final Kind[] kinds;

    /**
     * Each line's indentation as written, in columns, by line number.
     */
    final int[] actual;

    /**
     * Each line's indentation once repaired, in columns, by line number.
     */
    final int[] target;

    /**
     * Each judged line's expected indentation, in columns, by line number, which findings report.
     */
    final int[] expected;

    /**
     * Each line's first token, by line number, or {@code null} for a line not judged.
     */
    final Token[] firsts;

    /**
     * The first token of each line's unit, by line number.
     */
    final Token[] unitFirsts;

    /**
     * Computes the target indentation of every line, top-down, so that a line's target follows the targets of the lines
     * it depends on, and a whole block moves with its opening line in one pass.
     *
     * @param layout the file's layout
     */
    Indentation(Layout layout) {
        this.layout = layout;
        this.structure = new Structure(layout);
        int count = layout.lines().size() + 1;
        kinds = new Kind[count];
        actual = new int[count];
        target = new int[count];
        expected = new int[count];
        firsts = new Token[count];
        unitFirsts = new Token[count];
        int unit = layout.config().unitWidth();
        int continuation = layout.config().continuationUnits() * unit;
        Map<Object, Integer> contents = new HashMap<>();
        Map<Token, Token> splitValues = new IdentityHashMap<>();
        Set<Token> joinedValues = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Token> alignedNumbers = Lists.alignedNumbers(layout);
        for (KeyValuePairs.PairList pairs : KeyValuePairs.spanning(layout)) {
            for (int i = 0; i < pairs.pairs(); i++) {
                if (pairs.numericKeys()) {
                    alignedNumbers.add(pairs.key(i)[0]);
                }
                if (pairs.form() == KeyValuePairs.Form.SPLIT) {
                    splitValues.put(pairs.value(i)[0], pairs.key(i)[0]);
                } else {
                    joinedValues.add(pairs.value(i)[0]);
                }
            }
        }
        for (Layout.Line line : layout.lines()) {
            int n = line.number();
            actual[n] = layout.width(line.indentation());
            target[n] = actual[n];
            kinds[n] = Kind.NONE;
            if (line.insideToken() || line.isBlank(layout.text())) {
                continue;
            }
            if (!line.hasCode()) {
                kinds[n] = Kind.COMMENT;
                continue;
            }
            Token first = line.first();
            if (first.start() != line.start() + line.indentation().length() && !commentStarts(line)) {
                continue;
            }
            firsts[n] = first;
            Structure.Place place = structure.place(first);
            unitFirsts[n] = place.unitFirst();
            Layout.Block block = place.block();
            if (block != null && block.close() == first) {
                // Invariant: Structure.inside excludes the closer's owner from this block. If placement could
                // supply a pseudo-block here, that line would use ordinary indentation instead.
                assert !place.pseudo() : "A real closer cannot be inside a pseudo-block";
                Layout.Line openLine = layout.line(block.openLine());
                // Invariant: A first-token closer cannot share its line with an earlier opener. A shared line would
                // skip alignment.
                assert block.multiline() : "A line beginning with a closer follows the opener's line";
                if (openLine.last() == block.open()) {
                    kinds[n] = Kind.CLOSING;
                    expected[n] = target[referenceOf(block, continuation)];
                }
                continue;
            }
            Token key = splitValues.get(first);
            if (key != null) {
                kinds[n] = Kind.VALUE;
                expected[n] = target[layout.lineOf(key).number()] + unit;
                target[n] = expected[n];
                continue;
            }
            if (joinedValues.contains(first)) {
                continue;
            }
            int reference = place.pseudo() || block == null ? place.referenceLine() : referenceOf(block, continuation);
            int base = reference == 0 ? 0 : target[reference] + (place.label() ? 0 : unit);
            if (place.unitFirst() == first) {
                kinds[n] = Kind.UNIT_START;
                Object container = place.pseudo() || block == null ? List.of(reference, place.label()) : block;
                Integer content = contents.get(container);
                boolean table = (
                    block != null && !place.pseudo()
                    && (block.open().owner().kind() == Tree.Kind.NEW_ARRAY || alignedNumbers.contains(first))
                );
                if (content == null || table) {
                    expected[n] = base;
                    if (actual[n] < base) {
                        target[n] = base;
                    }
                    contents.put(container, target[n]);
                } else {
                    expected[n] = content;
                    target[n] = content;
                }
                continue;
            }
            int unitLine = layout.lineOf(place.unitFirst()).number();
            if (isStructural(first)) {
                kinds[n] = Kind.STRUCTURAL;
                expected[n] = target[unitLine];
            } else {
                kinds[n] = Kind.CONTINUATION;
                int wanted = target[unitLine] + continuation;
                if (unitLine == reference || unitLine == block(place)) {
                    wanted = Math.max(wanted, base);
                }
                boolean oneUnit = holdsOneUnit(place);
                expected[n] = oneUnit ? Math.max(target[unitLine], base) : wanted;
                if (aligned(line) || oneUnit && actual[n] == wanted) {
                    continue;
                }
            }
            target[n] = expected[n];
        }
        for (Layout.Line line : layout.lines()) {
            int n = line.number();
            if (kinds[n] == Kind.CLOSING) {
                target[n] = expected[n];
            }
        }
        commentsFollowCode();
    }

    /**
     * The line a block's content is indented from: the line that holds the opening marker (guideline 1). Nested
     * content adds its own indentation relative to the line it opens on, continuation line or not. One exception
     * applies with continuation indentation: the body of a statement or declaration is indented from the first line
     * of that statement or declaration, wherever its header wraps, as in
     * <pre>
     * if (a
     *         &amp;&amp; b) {
     *     body();
     * }
     * </pre>
     * Continuation indentation is added once for a statement, never once per wrap.
     *
     * @param block the block
     * @param continuation the continuation indentation in columns
     */
    private int referenceOf(Layout.Block block, int continuation) {
        if (continuation == 0 || !isStatementBody(block)) {
            return block.openLine();
        }
        return layout.lineOf(structure.place(block.open()).unitFirst()).number();
    }

    /**
     * Whether a block is the body of a statement or declaration: braces that do not belong to an expression, such as a
     * lambda's body, an anonymous class's body, a switch expression, or an array initializer.
     *
     * @param block the block
     */
    private static boolean isStatementBody(Layout.Block block) {
        Token open = block.open();
        if (!open.value().equals("{")) {
            return false;
        }
        Element owner = open.owner();
        Tree.Kind kind = owner.kind();
        if (kind == Tree.Kind.NEW_ARRAY || kind == Tree.Kind.SWITCH_EXPRESSION) {
            return false;
        }
        // Defensive decision: Do not apply statement-body indentation to a new brace owner.
        if (!BODY_OWNERS.contains(kind)) {
            // Unreachable defensive path: The brace productions and enum quirk use only the listed body owners.
            return false;
        }
        Element parent = owner.parent();
        // Defensive decision: A brace owner is nested today. Treat a future root-like owner as a body rather than a
        // continuation.
        if (parent == null) {
            // Unreachable defensive path: Span nesting parents every accepted brace owner. The root cannot own a brace.
            return true;
        }
        return (
            !(
                kind == Tree.Kind.BLOCK && parent.kind() == Tree.Kind.LAMBDA_EXPRESSION
                || parent.kind() == Tree.Kind.NEW_CLASS
            )
        );
    }

    /**
     * Whether a place is in a block that holds a single unit between markers on lines of their own, other than a body,
     * such as the condition of an {@code if} or a call's only argument. Its continuation lines may keep the indentation
     * of the unit's first line: the closing marker, not indentation, shows where the unit ends, and no other unit
     * follows that a continuation could be taken for.
     *
     * @param place where the token stands
     */
    private boolean holdsOneUnit(Structure.Place place) {
        return holdsOneUnit(layout, structure, place);
    }

    /**
     * Whether a place is in a block that holds a single unit between markers on lines of their own, other than a body.
     *
     * @param layout the file's layout
     * @param structure the structure of the file's blocks
     * @param place where the token stands
     *
     * @return whether it is
     */
    static boolean holdsOneUnit(Layout layout, Structure structure, Structure.Place place) {
        Layout.Block block = place.block();
        if (block == null || place.pseudo() || layout.line(block.openLine()).last() != block.open()) {
            return false;
        }
        // Invariant: The last-token opener precedes this unit's line. An inline pair would not qualify for this
        // exemption.
        assert block.multiline() : "A first-token unit after a last-token opener is in a multiline block";
        Token open = block.open();
        if (open.value().equals("{") && open.owner().kind() != Tree.Kind.NEW_ARRAY) {
            return false;
        }
        Token firstContent = layout.next(open);
        Token lastContent = layout.previous(block.close());
        // Defensive decision: An incomplete pair cannot qualify for single-unit indentation.
        if (firstContent == null || lastContent == null) {
            // Unreachable defensive path: Each neighbor scan stays between two significant paired markers.
            return false;
        }
        return (
            firstContent != block.close()
            && structure.place(firstContent).unitFirst() == place.unitFirst()
            && structure.place(lastContent).unitFirst() == place.unitFirst()
        );
    }

    /**
     * Whether a line's indentation differs from its target.
     *
     * @param line the line
     */
    boolean wrong(int line) {
        return kinds[line] != Kind.NONE && target[line] != actual[line];
    }

    /**
     * The line where a place's block opens.
     *
     * @param place the place
     *
     * @return the line, or -1 at the top level
     */
    private static int block(Structure.Place place) {
        return place.block() == null ? -1 : place.block().openLine();
    }

    /**
     * Whether a line starts with a comment followed by code.
     *
     * @param line the line
     */
    private boolean commentStarts(Layout.Line line) {
        Token token = layout.model().tokenAt(line.start() + line.indentation().length());
        return token.kind().isComment();
    }

    /**
     * Structural lines are not continuation lines: they keep the indentation of their unit's first line. They are an
     * opening delimiter of a body, a continuation keyword, a declaration after its annotations, and a keyword that
     * announces a declaration's type list, such as {@code implements}.
     *
     * @param first the first token
     */
    private boolean isStructural(Token first) {
        if (LongLines.isSpanKeyword(first)) {
            return true;
        }
        if (first.role() == Role.OPEN && first.value().equals("{")) {
            // Invariant: Brace grammar and the enum quirk assign exactly these owners. An unsupported owner would
            // need ordinary continuation placement.
            assert BODY_OWNERS.contains(first.owner().kind()) : "The brace has a recognized structural owner";
            return true;
        }
        if (first.role() == Role.KEYWORD) {
            if (CONTINUATION_KEYWORDS.contains(first.value())) {
                return true;
            }
            if (first.value().equals("while")) {
                // Invariant: The caller skips unit beginnings, which include ordinary while. If placement changes,
                // ordinary while must follow the usual continuation test.
                assert first.owner().kind() == Tree.Kind.DO_WHILE_LOOP : "A continuation while closes a do statement";
                return true;
            }
        }
        Token previous = layout.previous(first);
        // Invariant: The caller has already found the earlier unit start. Without it there could be no preceding
        // annotation.
        assert previous != null : "A continuation has a preceding significant token";
        return endsDeclarationAnnotation(previous);
    }

    /**
     * Whether a token is the last token of an annotation of a declaration's modifiers.
     *
     * @param token the token
     */
    private static boolean endsDeclarationAnnotation(Token token) {
        for (Element up = token.owner(); up != null; up = up.parent()) {
            if (up.kind() == Tree.Kind.ANNOTATION || up.kind() == Tree.Kind.TYPE_ANNOTATION) {
                // Invariant: Span nesting parents annotations. An orphan could not end a declaration prefix.
                assert up.parent() != null : "A positioned annotation has an enclosing element";
                return (
                    up.end() == token.end()
                    && (up.parent().kind() == Tree.Kind.MODIFIERS || isDeclaration(up.parent().kind()))
                );
            }
        }
        return false;
    }

    /**
     * Whether a kind of element is a declaration, whose annotations end on a line of their own before it.
     *
     * @param kind the kind
     *
     * @return whether it is a declaration
     */
    private static boolean isDeclaration(Tree.Kind kind) {
        if (kind == Tree.Kind.METHOD || kind == Tree.Kind.PACKAGE || kind == Tree.Kind.MODULE) {
            return true;
        }
        // Defensive decision: Keep direct declaration annotations aligned if a future grammar supplies them.
        if (DECLARATIONS_WITH_MODIFIERS.contains(kind)) {
            // Unreachable defensive path: These headers consume modifiers as a child, including their annotations.
            return true;
        }
        return false;
    }

    /**
     * Whether a line's first token starts at the column of a token on the nearest code line above: alignment.
     *
     * @param line the line
     */
    private boolean aligned(Layout.Line line) {
        int column = layout.visualColumn(line.first().start());
        for (int n = line.number() - 1; n >= 1; n--) {
            Layout.Line above = layout.line(n);
            if (!above.hasCode() || above.insideToken()) {
                continue;
            }
            for (Token token = above.first(); ; token = layout.next(token)) {
                // Invariant: The earlier line has code and this continuation follows it. A standalone scan would stop
                // at EOF.
                assert token != null : "The earlier code line has a first token and is followed by the continuation";
                if (token.start() >= above.contentEnd()) {
                    break;
                }
                if (token != above.first() && layout.visualColumn(token.start()) == column) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    /**
     * A comment-only line moves with the code line after it when it was indented like that line, so comments stay with
     * the code they describe.
     */
    private void commentsFollowCode() {
        int next = -1;
        for (int n = layout.lines().size(); n >= 1; n--) {
            if (kinds[n] == Kind.COMMENT) {
                if (next > 0 && actual[n] == actual[next] && target[next] != actual[next]) {
                    target[n] = target[next];
                }
            } else if (kinds[n] != Kind.NONE) {
                next = n;
            } else if (!layout.line(n).isBlank(layout.text())) {
                next = -1;
            }
        }
    }
}
