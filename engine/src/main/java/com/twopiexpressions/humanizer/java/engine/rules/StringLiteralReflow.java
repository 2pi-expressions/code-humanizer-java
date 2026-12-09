// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.engine.Configuration.LiteralReflow;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.nio.charset.CharsetEncoder;
import java.text.BreakIterator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Rebuilds an overlong, constant string expression from its decoded value. A repair preserves the value and the
 * expression's constant status, and leaves comments and any surrounding operations outside the replacement.
 */
final class StringLiteralReflow {

    private StringLiteralReflow() {
        // Static methods only.
    }

    /**
     * One string addition, kept as a pair so a chain can be collected without repeatedly copying its prefix.
     *
     * @param left the string or primitive value before the join
     * @param right the string or primitive value after the join
     */
    private record Join(Object left, Object right) {
    }

    /**
     * An edit indexed by the long lines it can fix.
     *
     * @param layout the parsed layout and formatting settings
     *
     * @return the candidate edits by one-based line number
     */
    static Map<Integer, Edit> edits(Layout layout) {
        Map<Integer, Edit> edits = new HashMap<>();
        for (Edit edit : candidates(layout, false)) {
            int opening = layout.lineOf(edit.start()).number();
            int closing = layout.lineOf(edit.end() - 1).number();
            for (int number = opening; number <= closing; number++) {
                edits.putIfAbsent(number, edit);
            }
        }
        return edits;
    }

    /**
     * Reflows eligible concatenations during explicit formatting, even when their lines already fit.
     *
     * @param layout the parsed layout and formatting settings
     *
     * @return findings for concatenations whose source can be rebuilt
     */
    static List<Violation> formattingViolations(Layout layout) {
        return candidates(layout, true).stream().map(edit -> Violation.repairable(
            layout, LongLines.LENGTH, edit.start(), edit.end(), "Reflow the constant string expression", List.of(edit)
        )).toList();
    }

    private static List<Edit> candidates(Layout layout, boolean formatting) {
        if (!layout.config().stringLiteralReflow()) {
            return List.of();
        }
        Candidates candidates = new Candidates(layout, formatting);
        candidates.scan(layout.model().unit(), null);
        return candidates.edits;
    }

    /**
     * Finds the constant string expressions to reflow and their replacements, outermost first: once an expression
     * is reflowed or settled, the scan does not enter its operands.
     */
    private static final class Candidates extends TreeScanner<Void, Void> {

        /**
         * The parsed layout and formatting settings.
         */
        private final Layout layout;

        /**
         * Whether this is explicit formatting, which also reflows expressions whose lines already fit.
         */
        private final boolean formatting;

        /**
         * Whether only prose is reflowed, as the {@code auto} mode chooses.
         */
        private final boolean automatic;

        /**
         * Whether a text block may replace the expression, which needs source level 15.
         */
        private final boolean textBlocks;

        /**
         * The replacements found so far.
         */
        private final List<Edit> edits = new ArrayList<>();

        /**
         * String operands of additions whose value is unknown, which are never reflowed on their own.
         */
        private final Set<Tree> fragments = Collections.newSetFromMap(new IdentityHashMap<>());

        /**
         * Prepares a scan of one file.
         *
         * @param layout the parsed layout and formatting settings
         * @param formatting whether this is explicit formatting
         */
        Candidates(Layout layout, boolean formatting) {
            this.layout = layout;
            this.formatting = formatting;
            this.automatic = layout.config().stringLiteralReflowMode() == LiteralReflow.AUTO;
            this.textBlocks = layout.config().stringLiteralTextBlocks() && layout.model().sourceLevel() >= 15;
        }

        @Override
        public Void scan(Tree tree, Void unused) {
            if (tree != null && !fragments.contains(tree) && switch (tree.getKind()) {
                case STRING_LITERAL, PLUS, PARENTHESIZED -> true;
                default -> false;
            }) {
                if (candidate(tree)) {
                    return null;
                }
            }
            return super.scan(tree, unused);
        }

        /**
         * Settles one string literal, addition, or parenthesized expression: adds its replacement when it is a
         * constant string to reflow.
         *
         * @param tree the expression
         *
         * @return whether the expression is settled, so that the scan skips its operands
         */
        private boolean candidate(Tree tree) {
            // Defensive decision: javac positions the expressions we scan. An unpositioned expression must keep its
            // original text.
            if (layout.model().element(tree) == null) {
                // Unreachable defensive path: Span collection indexes these expressions as positioned by javac.
                return false;
            }
            Token first = layout.model().firstToken(tree);
            Token last = layout.model().lastToken(tree);
            Layout.Line opening = layout.lineOf(first);
            boolean reflowQuotes = reflowsQuotes(last, opening, layout.lineOf(last.end() - 1));
            if (!reflowQuotes && !(formatting && textBlocks)) {
                return true;
            }
            Object value = constant(layout, tree);
            if (!(value instanceof String || value instanceof Join)) {
                if (automatic && tree.getKind() == Tree.Kind.PLUS) {
                    protectFragments(tree);
                }
                return false;
            }

            if (formatting && !(value instanceof Join)) {
                return true;
            }
            String decoded = flatten(value);
            if (automatic && !Prose.looksLikeProse(decoded)) {
                return true;
            }

            String eol = lineTerminator(opening);
            if (interrupted(first, last, eol)) {
                return automatic || formatting;
            }
            String replacement = textBlocks ? textBlockReplacement(layout, first, last, decoded, eol) : null;
            if (replacement == null && !reflowQuotes) {
                return true;
            }
            if (replacement == null) {
                replacement = quotedReplacement(tree, first, last, decoded, eol);
            }
            if (replacement == null) {
                return automatic || formatting;
            }
            if (!formatting || !replacement.equals(layout.text().substring(first.start(), last.end()))) {
                edits.add(new Edit(first.start(), last.end(), replacement));
            }
            return true;
        }

        /**
         * Whether the expression's quoted strings are to be reflowed: in formatting when it spans lines, and
         * otherwise when one of its lines is too long at or after the expression.
         *
         * @param last the expression's last token
         * @param opening the line where the expression starts
         * @param closing the line where it ends
         *
         * @return whether to reflow the quoted strings
         */
        private boolean reflowsQuotes(Token last, Layout.Line opening, Layout.Line closing) {
            int max = layout.config().maxLineLength();
            return (
                formatting && opening != closing
                || layout.lines().subList(opening.number() - 1, closing.number()).stream()
                .anyMatch(line -> layout.length(line) > max && layout.visualColumn(
                    Math.min(last.end(), line.contentEnd())
                ) >= max)
            );
        }

        /**
         * The line terminator a replacement uses: the one that ends the expression's first line, or the line before
         * when the expression's line has none.
         *
         * @param opening the line where the expression starts
         *
         * @return the line terminator
         */
        private String lineTerminator(Layout.Line opening) {
            Layout.Line ending = (
                opening.end() == opening.contentEnd() && opening.number() > 1
                ? layout.line(opening.number() - 1) : opening
            );
            return layout.model().lineTerminatorAt(ending.start());
        }

        /**
         * Whether a comment or a different line terminator interrupts the expression, which a replacement would
         * lose.
         *
         * @param first the expression's first token
         * @param last the expression's last token
         * @param eol the line terminator a replacement uses
         *
         * @return whether the expression holds such a token
         */
        private boolean interrupted(Token first, Token last, String eol) {
            for (int i = first.index(); i <= last.index(); i++) {
                Token token = layout.model().tokens().get(i);
                if (
                    token.kind().isComment() || token.kind() == TokenKind.LINE_TERMINATOR && !token.text().equals(eol)
                ) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Rebuilds the expression from quoted strings: aligned under its first string when formatting an
         * expression that starts its line without continuation indentation, and otherwise one string per line.
         *
         * @param tree the expression
         * @param first the expression's first token
         * @param last the expression's last token
         * @param decoded the expression's value
         * @param eol the line terminator to use
         *
         * @return the replacement, or {@code null} when none fits
         */
        private String quotedReplacement(Tree tree, Token first, Token last, String decoded, String eol) {
            boolean grouped = tree instanceof ParenthesizedTree;
            String aligned = null;
            if (formatting && !grouped && layout.config().continuationUnits() == 0 && layout.startsLine(first)) {
                aligned = alignedReplacement(layout, first, last, decoded, eol);
            }
            return aligned != null ? aligned : replacement(layout, first, last, grouped, decoded, eol);
        }

        /**
         * An addition with an unknown value cannot justify reflowing one of its literal operands. The scanner
         * can still inspect independent expressions, such as arguments of calls that supply an operand.
         *
         * @param tree the expression whose string-addition operands are protected from reflow
         */
        private void protectFragments(Tree tree) {
            if (tree instanceof BinaryTree binary && tree.getKind() == Tree.Kind.PLUS) {
                fragments.add(tree);
                protectFragments(binary.getLeftOperand());
                protectFragments(binary.getRightOperand());
            } else if (tree instanceof ParenthesizedTree group) {
                fragments.add(tree);
                protectFragments(group.getExpression());
            } else if (tree.getKind() == Tree.Kind.STRING_LITERAL) {
                fragments.add(tree);
            }
        }
    }

    /**
     * Evaluates only written primitive and string literals, parentheses, and addition. In particular, numbers
     * added before the first string use Java's numeric promotion and overflow, and null is excluded.
     *
     * @param layout the parsed layout
     * @param tree the expression to evaluate
     *
     * @return its value or join, or null for unsupported expressions
     */
    private static Object constant(Layout layout, Tree tree) {
        if (tree instanceof LiteralTree literal) {
            Object value = literal.getValue();
            if (!(value instanceof String) || ordinary(layout.model().firstToken(tree))) {
                return value;
            }
            return null;
        }
        if (tree instanceof ParenthesizedTree group) {
            return constant(layout, group.getExpression());
        }
        if (!(tree instanceof BinaryTree binary) || tree.getKind() != Tree.Kind.PLUS) {
            return null;
        }
        Object left = constant(layout, binary.getLeftOperand());
        if (left == null) {
            return null;
        }
        Object right = constant(layout, binary.getRightOperand());
        if (right == null) {
            return null;
        }
        if (left instanceof String || left instanceof Join || right instanceof String || right instanceof Join) {
            return new Join(left, right);
        }
        return sum(left, right);
    }

    private static Object sum(Object left, Object right) {
        Object a = left instanceof Character character ? (int) character : left;
        Object b = right instanceof Character character ? (int) character : right;
        if (!(a instanceof Number first) || !(b instanceof Number second)) {
            return null;
        }
        if (first instanceof Double || second instanceof Double) {
            return first.doubleValue() + second.doubleValue();
        }
        if (first instanceof Float || second instanceof Float) {
            return first.floatValue() + second.floatValue();
        }
        if (first instanceof Long || second instanceof Long) {
            return first.longValue() + second.longValue();
        }
        return first.intValue() + second.intValue();
    }

    private static String flatten(Object value) {
        StringBuilder text = new StringBuilder();
        Deque<Object> pending = new ArrayDeque<>();
        pending.push(value);
        while (!pending.isEmpty()) {
            Object next = pending.pop();
            if (next instanceof Join join) {
                pending.push(join.right());
                pending.push(join.left());
            } else {
                text.append(next);
            }
        }
        return text.toString();
    }

    /**
     * Whether this is a written string token with an ordinary quote delimiter.
     *
     * @param token a significant source token
     */
    private static boolean ordinary(Token token) {
        return (
            token.owner().kind() == Tree.Kind.STRING_LITERAL
            && token.text().startsWith("\"") && !token.isTextBlock()
        );
    }

    /**
     * A trailing join lets adjacent quoted fragments share their left edge.
     *
     * @param layout the parsed layout and formatting settings
     * @param left the last token of the left operand
     * @param operator the operator token
     * @param right the first token of the right operand
     */
    static boolean alignedJoin(Layout layout, Token left, Token operator, Token right) {
        return (
            layout.config().stringLiteralReflow()
            && operator.value().equals("+") && ordinary(left) && ordinary(right)
            && layout.lineOf(left) == layout.lineOf(operator) && layout.startsLine(right)
            && layout.lineOf(right).number() == layout.lineOf(left).number() + 1
            && layout.visualColumn(left.start()) == layout.visualColumn(right.start())
        );
    }

    /**
     * Builds a single quoted value or a parenthesized block, accounting for the unchanged prefix and suffix.
     *
     * @param layout the parsed layout and formatting settings
     * @param first the first token of the expression
     * @param last the last token of the expression
     * @param grouped whether the expression already has parentheses
     * @param value the full string value
     * @param eol the physical line terminator to use
     *
     * @return the replacement, or null if it cannot fit
     */
    private static String replacement(
        Layout layout,
        Token first,
        Token last,
        boolean grouped,
        String value,
        String eol
    ) {
        int max = layout.config().maxLineLength();
        Layout.Line opening = layout.lineOf(first);
        Layout.Line closing = layout.lineOf(last.end() - 1);
        int prefix = layout.visualColumn(first.start());
        int indentation = layout.visualColumn(opening.start() + opening.indentation().length());
        String inner = layout.indentation(indentation + layout.config().unitWidth());
        Encoded encoded = new Encoded(value, layout.model().source().charset().newEncoder());
        boolean rows = value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        int quotesAndGroup = grouped ? 4 : 2;
        if (
            !rows && layout.visualColumn(
                last.end(), closing.contentEnd(), prefix + encoded.text.length() + quotesAndGroup
            ) <= max
        ) {
            String single = '"' + encoded.text + '"';
            return grouped ? "(" + single + ")" : single;
        }
        if (prefix + 1 > max || layout.visualColumn(last.end(), closing.contentEnd(), indentation + 1) > max) {
            return null;
        }
        int capacity = max - indentation - layout.config().unitWidth() - 2;
        List<String> pieces = encoded.pieces(capacity, capacity);
        if (pieces == null) {
            return null;
        }
        return "(" + eol + inner + quotePieces(pieces, eol, inner) + eol + opening.indentation() + ")";
    }

    /**
     * Reuses the first quote's column when continuation indentation permits its siblings to stay in that column.
     * A reassembled unparenthesized addition retains its precedence in the enclosing expression.
     *
     * @param layout the parsed layout and formatting settings
     * @param first the first token of the expression
     * @param last the last token of the expression
     * @param value the recomposed string
     * @param eol the physical line terminator
     *
     * @return aligned fragments, or null if reflow needs a different layout
     */
    private static String alignedReplacement(Layout layout, Token first, Token last, String value, String eol) {
        Layout.Line closing = layout.lineOf(last.end() - 1);
        String suffix = layout.text().substring(last.end(), closing.contentEnd());
        if (suffix.indexOf('\t') >= 0) {
            return null;
        }

        int capacity = layout.config().maxLineLength() - layout.visualColumn(first.start()) - 2;
        Encoded encoded = new Encoded(value, layout.model().source().charset().newEncoder());
        List<String> pieces = encoded.pieces(capacity, capacity - layout.width(suffix));
        return pieces == null ? null : quotePieces(pieces, eol, layout.lineOf(first).indentation());
    }

    private static String quotePieces(List<String> pieces, String eol, String indent) {
        return '"' + String.join("\" +" + eol + indent + '"', pieces) + '"';
    }

    /**
     * Uses actual source rows for the value's LF characters. The standalone closing delimiter fixes the
     * common indentation that javac strips. A text block is one literal, including in a larger expression.
     *
     * @param layout the parsed layout and formatting settings
     * @param first the first token of the expression
     * @param last the last token of the expression
     * @param value the recomposed string
     * @param eol the physical line terminator
     *
     * @return a text block, or null if unavailable or unsuitable
     */
    private static String textBlockReplacement(Layout layout, Token first, Token last, String value, String eol) {
        if (!value.endsWith("\n")) {
            return null;
        }
        int max = layout.config().maxLineLength();
        int indentColumn = layout.width(layout.lineOf(first).indentation()) + layout.config().unitWidth();
        Layout.Line closing = layout.lineOf(last.end() - 1);
        if (
            layout.visualColumn(first.start()) + 3 > max
            || layout.visualColumn(last.end(), closing.contentEnd(), indentColumn + 3) > max
        ) {
            return null;
        }
        String indent = layout.indentation(indentColumn);
        StringBuilder block = new StringBuilder("\"\"\"").append(eol);
        CharsetEncoder encoder = layout.model().source().charset().newEncoder();
        for (String row : value.substring(0, value.length() - 1).split("\n", -1)) {
            if (!row.isEmpty()) {
                String spelled = blockRow(row, encoder);
                if (spelled == null || indentColumn + spelled.length() > max) {
                    return null;
                }
                block.append(indent).append(spelled);
            }
            block.append(eol);
        }
        return block.append(indent).append("\"\"\"").toString();
    }

    /**
     * Escapes only the quotes that could close the block. The final ASCII space becomes an escape so
     * javac retains all preceding spaces. If an uncommon trailing space cannot be written directly
     * without stripping, the caller falls back to an ordinary quoted string.
     *
     * @param row a nonempty row of the decoded string
     * @param encoder the source character encoder
     *
     * @return the escaped row, or null if the row's trailing whitespace cannot be preserved
     */
    private static String blockRow(String row, CharsetEncoder encoder) {
        int last = row.codePointBefore(row.length());
        if (Character.isWhitespace(last) && " \t\r\f".indexOf(last) < 0) {
            return null;
        }
        StringBuilder spelled = new StringBuilder();
        int quotes = 0;
        for (int at = 0; at < row.length();) {
            int next = row.offsetByCodePoints(at, 1);
            String character = row.substring(at, next);
            if (character.equals("\"")) {
                if (++quotes == 3) {
                    spelled.append('\\');
                    quotes = 0;
                }
                spelled.append('"');
            } else {
                quotes = 0;
                spelled.append(next == row.length() && last == ' ' ? "\\s" : spell(character, encoder));
            }
            at = next;
        }
        return spelled.toString();
    }

    /**
     * A spelling in which every value character has a source offset. Breaks use the decoded value, while budgeting
     * uses the escaped source width. Neither an escape sequence nor a grapheme can be cut in two.
     */
    private static final class Encoded {
        private final String value;
        private final String text;
        private final int[] offsets;
        private final BitSet graphemes;
        private final BitSet words;
        private final BitSet urlInteriors = new BitSet();
        private final BitSet urlEdges = new BitSet();

        Encoded(String value, CharsetEncoder encoder) {
            this.value = value;
            StringBuilder spelled = new StringBuilder();
            offsets = new int[value.length() + 1];
            for (int at = 0; at < value.length();) {
                offsets[at] = spelled.length();
                int next = value.offsetByCodePoints(at, 1);
                spelled.append(spell(value.substring(at, next), encoder));
                at = next;
            }
            offsets[value.length()] = spelled.length();
            text = spelled.toString();
            graphemes = boundaries(BreakIterator.getCharacterInstance(Locale.ROOT), value);
            words = boundaries(BreakIterator.getLineInstance(Locale.ROOT), value);
            for (ReflowUrls.Span url : ReflowUrls.find(value)) {
                urlInteriors.set(url.start() + 1, url.end());
                urlEdges.set(url.start());
                urlEdges.set(url.end());
            }
        }

        List<String> pieces(int capacity, int lastCapacity) {
            List<String> pieces = new ArrayList<>();
            int start = 0;
            while (start < value.length()) {
                int end = rowEnd(start);
                int bulletGapEnd = bulletGapEnd(start, end);
                while (start < end) {
                    int limit = end < value.length() ? capacity - 2 : lastCapacity;
                    int cut = end;
                    if (offsets[end] - offsets[start] > limit) {
                        cut = softCut(start, end, capacity - 2, bulletGapEnd);
                        if (cut <= start) {
                            return null;
                        }
                    }
                    pieces.add(text.substring(offsets[start], offsets[cut]));
                    start = cut;
                }
            }
            return pieces.isEmpty() ? List.of("") : pieces;
        }

        private int rowEnd(int start) {
            for (int at = start; at < value.length(); at++) {
                char c = value.charAt(at);
                if (c == '\r') {
                    return at + (at + 1 < value.length() && value.charAt(at + 1) == '\n' ? 2 : 1);
                }
                if (c == '\n') {
                    return at + 1;
                }
            }
            return value.length();
        }

        private int bulletGapEnd(int start, int end) {
            int at = start;
            while (at < end && horizontal(value.charAt(at))) {
                at++;
            }
            if (at + 1 < end && "-+*•".indexOf(value.charAt(at)) >= 0 && horizontal(value.charAt(at + 1))) {
                do {
                    at++;
                } while (at < end && horizontal(value.charAt(at)));
                return at;
            }
            return start;
        }

        private int softCut(int start, int end, int capacity, int bulletGapEnd) {
            int space = -1;
            int word = -1;
            int insideUrl = -1;
            int firstContent = start;
            while (firstContent < end && horizontal(value.charAt(firstContent))) {
                firstContent++;
            }
            for (int at = graphemes.nextSetBit(start + 1); ; at = graphemes.nextSetBit(at + 1)) {
                // Invariant: The index includes the end of this search. Without it the scan would stop at the last
                // indexed boundary.
                assert at >= 0 : "The grapheme index includes a boundary at or beyond the row end";
                if (at >= end) {
                    break;
                }
                if (offsets[at] - offsets[start] > capacity) {
                    break;
                }
                if (at <= bulletGapEnd) {
                    continue;
                }
                int before = value.codePointBefore(at);
                int after = value.codePointAt(at);
                if (glued(before) || glued(after)) {
                    continue;
                }
                if (urlEdges.get(at) && usableUrlEdge(at, firstContent, capacity)) {
                    word = at;
                }
                if (horizontal(after) && !horizontal(before)) {
                    space = at;
                } else if (
                    !horizontal(before) && after != '\r' && after != '\n'
                    && (words.get(at) || wordCharacter(before) != wordCharacter(after))
                    && !hyphen(after) && (!hyphen(before) || betweenWords(at, after))
                ) {
                    if (urlInteriors.get(at)) {
                        insideUrl = at;
                    } else {
                        word = at;
                    }
                }
            }
            if (space > start) {
                return space;
            }
            return word > start ? word : insideUrl;
        }

        private boolean usableUrlEdge(int at, int firstContent, int capacity) {
            if (at != firstContent) {
                return true;
            }
            // When only whitespace precedes an oversized link, take a useful cut within it instead.
            int urlEnd = urlInteriors.nextClearBit(at + 1);
            return offsets[urlEnd] - offsets[at] <= capacity;
        }

        private boolean betweenWords(int afterHyphen, int following) {
            return (
                afterHyphen >= 2 && wordCharacter(value.codePointBefore(afterHyphen - 1))
                && wordCharacter(following)
            );
        }
    }

    private static BitSet boundaries(BreakIterator iterator, String value) {
        BitSet boundaries = new BitSet();
        iterator.setText(value);
        for (int at = iterator.first(); at != BreakIterator.DONE; at = iterator.next()) {
            boundaries.set(at);
        }
        return boundaries;
    }

    private static boolean horizontal(int value) {
        return value == ' ' || value == '\t';
    }

    private static boolean hyphen(int value) {
        return "-‐–".indexOf(value) >= 0;
    }

    private static boolean glued(int value) {
        return "\u00a0\u2011\u202f\u2060\ufeff".indexOf(value) >= 0;
    }

    private static boolean wordCharacter(int value) {
        return Character.isLetterOrDigit(value) || Character.getType(value) == Character.NON_SPACING_MARK;
    }

    private static String spell(String character, CharsetEncoder encoder) {
        int value = character.codePointAt(0);
        return switch (value) {
            case '"' -> "\\\"";
            case '\\' -> "\\\\";
            case '\r' -> "\\r";
            case '\n' -> "\\n";
            case '\t' -> "\\t";
            case '\b' -> "\\b";
            case '\f' -> "\\f";
            default -> (
                value >= ' ' && value < 127 || !Character.isISOControl(value)
                && Character.getType(value) != Character.FORMAT && encoder.canEncode(character)
                ? character
                : character.chars().mapToObj(unit -> String.format(Locale.ROOT, "\\u%04x", unit))
                .reduce("", String::concat)
            );
        };
    }
}
