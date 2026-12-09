// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Key-value lists: the arguments of a call that builds a map from alternating keys and values, such as
 * {@code Map.of("a", 1, "b", 2)}, calls explicitly configured to take pairs, and the pairs that end any other
 * argument list or array initializer when their keys are literals of one type, such as
 * {@code format(template, "name", name, "count", count)}. When such a list spans lines, its pairs take the first
 * of these layouts that fits:
 * <ol>
 *   <li>each pair on a line of its own, the values aligned in one column after the longest key; with numeric alignment
 *   on, keys that are all number literals, and values that are, align on their decimal points, or on the right for
 *   integers, when that fits too;</li>
 *   <li>with {@code key-value-alignment} {@code preferred}, each pair on a line of its own without alignment;</li>
 *   <li>each key and each value on a line of its own, each value one unit deeper than its key.</li>
 * </ol>
 * The first two fit when every key and every value is written on one line, with no comment between them, and every
 * pair's line fits the maximum line length. Elements before the pairs are laid out as in any list, one per line. A list
 * on one line, or with all its elements on one line after its opening bracket, does not span lines and is not judged.
 */
public final class KeyValuePairs {

    /**
     * When a key-value list spans lines, it takes the first of its layouts that fits.
     */
    public static final String LAYOUT = "key-value-pairs";

    /**
     * The calls whose arguments alternate keys and values, by the trailing names of the method they call: the JDK's
     * {@code Map.of}, and the factories of Guava, Vavr, and Eclipse Collections that take the same form.
     */
    private static final List<List<String>> FACTORIES = List.of(
        List.of("Map", "of"),
        List.of("ImmutableMap", "of"),
        List.of("ImmutableSortedMap", "of"),
        List.of("ImmutableBiMap", "of"),
        List.of("ImmutableMultimap", "of"),
        List.of("ImmutableListMultimap", "of"),
        List.of("ImmutableSetMultimap", "of"),
        List.of("HashMap", "of"),
        List.of("LinkedHashMap", "of"),
        List.of("TreeMap", "of"),
        List.of("Maps", "immutable", "of"),
        List.of("Maps", "immutable", "with"),
        List.of("Maps", "mutable", "of"),
        List.of("Maps", "mutable", "with"),
        List.of("Maps", "fixedSize", "of"),
        List.of("Maps", "fixedSize", "with"),
        List.of("UnifiedMap", "newWithKeysValues")
    );

    /**
     * The kinds of literals that can be keys of pairs that no known factory announces: those of the primitive types and
     * of {@code String}, except {@code boolean}, whose two values make flags far more often than keys.
     */
    private static final Set<Tree.Kind> LITERALS = EnumSet.of(
        Tree.Kind.INT_LITERAL,
        Tree.Kind.LONG_LITERAL,
        Tree.Kind.FLOAT_LITERAL,
        Tree.Kind.DOUBLE_LITERAL,
        Tree.Kind.CHAR_LITERAL,
        Tree.Kind.STRING_LITERAL
    );

    /**
     * The fewest pairs with literal keys that make the end of a list a key-value list when no known factory announces
     * it.
     */
    static final int LITERAL_PAIRS_MINIMUM = 2;

    /**
     * Not instantiable: static members only.
     */
    private KeyValuePairs() {
        // Static members only.
    }

    /**
     * The layouts of a key-value list that spans lines, in order of preference.
     */
    enum Form {
        /**
         * Each pair on a line of its own, the values aligned after the longest key.
         */
        ALIGNED,

        /**
         * Each pair on a line of its own, one space after each key's comma.
         */
        UNALIGNED,

        /**
         * Each key and each value on a line of its own, each value one unit deeper than its key.
         */
        SPLIT,
    }

    /**
     * Where the pairs of a key-value list begin, or -1 when the list has none. The list is an argument list or an array
     * initializer. Its pairs are:
     * <ul>
     *   <li>all its elements, when it holds the arguments of a known pair-taking call with an even number of arguments,
     *   at least two;</li>
     *   <li>otherwise the last pairs, counted from the end, whose keys are distinct literals of one type, a primitive
     *   type other than {@code boolean} or {@code String}, and whose values are not literals like their keys, when
     *   there are at least {@value #LITERAL_PAIRS_MINIMUM} of them. A number may be negative, and numbers of all types
     *   are alike, as are strings and {@code null}. A repeated key ends the pairs, as a map holds each key once, so
     *   that positions such as the zeros of {@code arraycopy(source, 0, target, 0, length)} are not taken for keys; so
     *   does a value like its key, as in {@code {1, 2.5, 3, 4.5}} or {@code List.of("a", "b", "c", "d")}, where nothing
     *   tells keys from values.</li>
     * </ul>
     *
     * @param layout the file's layout
     * @param list the list
     *
     * @return the index of the first key, or -1
     */
    static int pairStart(Layout layout, Lists.ListOf list) {
        List<Token[]> elements = list.elements();
        if (list.block() == null || elements.size() < 2) {
            return -1;
        }
        // Defensive decision: A mismatched list cannot safely pair keys and values.
        if (list.commas().size() != elements.size() - 1) {
            // Unreachable defensive path: The paired list builder records one separator between each pair of items.
            return -1;
        }
        Element owner = list.opener().owner();
        boolean arguments = (
            list.opener().value().equals("(")
            && (owner.kind() == Tree.Kind.METHOD_INVOCATION || owner.kind() == Tree.Kind.NEW_CLASS)
        );
        boolean array = list.opener().value().equals("{");
        // Invariant: Lists.isList classifies paired braces only for arrays. Another brace owner would have to
        // remain outside pair layout.
        assert !array || owner.kind() == Tree.Kind.NEW_ARRAY : "A paired brace list is an array initializer";
        if (!arguments && !array) {
            return -1;
        }
        if (owner.tree() instanceof MethodInvocationTree call && elements.size() % 2 == 0) {
            // Invariant: The invocation grammar consumes each argument as a child and the outer commas separate
            // those children. A mismatch would require literal-pair inference only.
            assert call.getArguments().size() == elements.size() : "Collected pairs account for all call arguments";
            if (acceptsPairs(call.getMethodSelect(), layout.config().keyValueMethods())) {
                return 0;
            }
        }
        Tree.Kind type = literal(layout, elements.get(elements.size() - 2));
        Tree.Kind family = type == null ? null : family(type);
        Set<String> keys = new HashSet<>();
        int start = elements.size();
        while (
            type != null && start >= 2 && literal(layout, elements.get(start - 2)) == type
            && family(layout, elements.get(start - 1)) != family && keys.add(
                Lists.text(layout, elements.get(start - 2))
            )
        ) {
            start -= 2;
        }
        return elements.size() - start < 2 * LITERAL_PAIRS_MINIMUM ? -1 : start;
    }

    /**
     * Whether a list is a key-value list, wholly or in its last elements.
     *
     * @param layout the file's layout
     * @param list the list
     *
     * @return whether it is one
     */
    static boolean isPairList(Layout layout, Lists.ListOf list) {
        return pairStart(layout, list) >= 0;
    }

    /**
     * The kind of literal an element is, a number possibly negative, or {@code null} when it is not a literal of a
     * primitive type or of {@code String}.
     *
     * @param layout the file's layout
     * @param element the element's first and last token
     */
    private static Tree.Kind literal(Layout layout, Token[] element) {
        Tree.Kind kind = element[1].owner().kind();
        if (!LITERALS.contains(kind)) {
            return null;
        }
        return element[0] == element[1] || Lists.isNumber(layout, element) ? kind : null;
    }

    /**
     * The family of an element for telling a value like its key: that of its literal, with {@code null} among the
     * strings, which a table of strings may hold, or {@code null} when it is not a literal.
     *
     * @param layout the file's layout
     * @param element the element's first and last token
     */
    private static Tree.Kind family(Layout layout, Token[] element) {
        if (element[0] == element[1] && element[0].owner().kind() == Tree.Kind.NULL_LITERAL) {
            return Tree.Kind.STRING_LITERAL;
        }
        Tree.Kind kind = literal(layout, element);
        return kind == null ? null : family(kind);
    }

    /**
     * The family of a kind of literal: one for all numbers, whose literals of different types are written into one
     * array alike, such as {@code 1} and {@code 2.5} into a {@code double[]}, and the kind itself otherwise.
     *
     * @param kind the kind
     */
    private static Tree.Kind family(Tree.Kind kind) {
        return Lists.NUMBERS.contains(kind) ? Tree.Kind.DOUBLE_LITERAL : kind;
    }

    /**
     * Whether the source selector matches a configured method exactly or ends in the name of a built-in map factory.
     *
     * @param select the method select of a call
     * @param configuredMethods the project's exact source selectors
     *
     * @return whether the call takes pairs
     */
    private static boolean acceptsPairs(ExpressionTree select, List<String> configuredMethods) {
        List<String> names = new ArrayList<>();
        ExpressionTree part = select;
        while (part instanceof MemberSelectTree member) {
            names.add(member.getIdentifier().toString());
            part = member.getExpression();
        }
        if (part instanceof IdentifierTree identifier) {
            names.add(identifier.getName().toString());
        }
        Collections.reverse(names);
        if (
            !configuredMethods.isEmpty() && part instanceof IdentifierTree
            && configuredMethods.contains(String.join(".", names))
        ) {
            return true;
        }
        for (List<String> factory : FACTORIES) {
            if (
                names.size() >= factory.size() && names.subList(names.size() - factory.size(), names.size()).equals(
                    factory
                )
            ) {
                return true;
            }
        }
        return false;
    }

    /**
     * The key-value lists of a file that span lines, each with the layout it takes.
     *
     * @param layout the file's layout
     *
     * @return the lists
     */
    static List<PairList> spanning(Layout layout) {
        List<PairList> pairLists = new ArrayList<>();
        for (Lists.ListOf list : Lists.lists(layout)) {
            int start = list.spans(layout) ? pairStart(layout, list) : -1;
            if (start >= 0) {
                pairLists.add(new PairList(layout, list, start));
            }
        }
        return pairLists;
    }

    /**
     * The commas that follow keys in the key-value lists of a file: a long line does not break after them, so that a
     * key stays with its value.
     *
     * @param layout the file's layout
     *
     * @return the commas
     */
    static Set<Token> keyCommas(Layout layout) {
        Set<Token> commas = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Lists.ListOf list : Lists.lists(layout)) {
            int start = pairStart(layout, list);
            for (int i = start; i >= 0 && i < list.commas().size(); i += 2) {
                commas.add(list.commas().get(i));
            }
        }
        return commas;
    }

    /**
     * The pairs of each key-value list that spans lines take the first of their layouts that fits. Repair moves the
     * keys, values, and separators into that layout; the block layout rules then indent the lines.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    static List<Violation> violations(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (PairList pairs : spanning(layout)) {
            Violation violation = pairs.violation();
            if (violation != null) {
                violations.add(violation);
            }
        }
        return violations;
    }

    /**
     * A key-value list that spans lines, with the layout its pairs take.
     */
    static final class PairList {

        /**
         * The file's layout.
         */
        private final Layout layout;

        /**
         * The list, its elements from {@link #start} on alternating keys and values.
         */
        private final Lists.ListOf list;

        /**
         * The index of the first key among the list's elements; the elements before it are laid out as in any list.
         */
        private final int start;

        /**
         * The number of pairs.
         */
        private final int pairs;

        /**
         * The indentation of the keys, in columns.
         */
        private final int content;

        /**
         * Each key's width, in columns, when every pair can share a line.
         */
        private final int[] keyWidths;

        /**
         * The width of the widest key, in columns.
         */
        private final int widest;

        /**
         * The spaces each key moves right in the aligned form, so that numbers align on their decimal points, or on the
         * right for integers; all zero when the keys are not all numbers, numeric alignment is off, or it does not fit.
         */
        private final int[] keyShifts;

        /**
         * The width of the keys' column, in columns: the widest key, or the widest key once moved right as numbers.
         */
        private final int keyColumn;

        /**
         * Whether the aligned form aligns the keys as numbers.
         */
        private final boolean numericKeys;

        /**
         * The spaces each value moves right in the aligned form, so that numbers align on their decimal points, or on
         * the right for integers; all zero when the values are not all numbers, numeric alignment is off, or it does
         * not fit.
         */
        private final int[] shifts;

        /**
         * Whether the aligned form aligns the values as numbers.
         */
        private final boolean numeric;

        /**
         * The layout the list takes: the first that fits.
         */
        private final Form form;

        /**
         * Measures a list and chooses its layout.
         *
         * @param layout the file's layout
         * @param list the list
         * @param start the index of its first key
         */
        PairList(Layout layout, Lists.ListOf list, int start) {
            this.layout = layout;
            this.list = list;
            this.start = start;
            this.pairs = (list.elements().size() - start) / 2;
            int[] keyPoints = new int[pairs];
            int keyLeft = 0;
            boolean keyNumbers = layout.config().numericAlignment();
            for (int i = 0; i < pairs && keyNumbers; i++) {
                keyNumbers = Lists.isNumber(layout, key(i));
                keyPoints[i] = keyNumbers ? Lists.alignmentPoint(Lists.text(layout, key(i))) : 0;
                keyLeft = Math.max(keyLeft, keyPoints[i]);
            }
            int base = layout.width(layout.lineOf(list.opener()).indentation()) + layout.config().unitWidth();
            Token firstElement = list.elements().get(0)[0];
            Token firstKey = key(0)[0];
            if (start > 0 && layout.startsLine(firstElement)) {
                this.content = Math.max(base, layout.width(layout.lineOf(firstElement).indentation()));
            } else if (layout.startsLine(firstKey)) {
                int shift = keyNumbers ? keyLeft - keyPoints[0] : 0;
                this.content = Math.max(base, layout.width(layout.lineOf(firstKey).indentation()) - shift);
            } else {
                this.content = base;
            }
            this.keyWidths = new int[pairs];
            int[] rests = new int[pairs];
            boolean oneLine = true;
            int wide = 0;
            for (int i = 0; i < pairs; i++) {
                Token[] key = key(i);
                Token[] value = value(i);
                if (!withinLine(key[0], key[1]) || !withinLine(value[0], value[1]) || hasComment(key[1], value[0])) {
                    oneLine = false;
                    continue;
                }
                keyWidths[i] = width(key[0].start(), key[1].end());
                rests[i] = width(value[0].start(), value[1].end()) + suffix(i);
                wide = Math.max(wide, keyWidths[i]);
            }
            this.widest = wide;
            int[] points = new int[pairs];
            int left = 0;
            boolean numbers = oneLine && layout.config().numericAlignment();
            for (int i = 0; i < pairs && numbers; i++) {
                numbers = Lists.isNumber(layout, value(i));
                points[i] = numbers ? Lists.alignmentPoint(Lists.text(layout, value(i))) : 0;
                left = Math.max(left, points[i]);
            }
            int max = layout.config().maxLineLength();
            boolean aligned = oneLine;
            boolean unaligned = (
                oneLine && layout.config().keyValueAlignment() == Configuration.KeyValueAlignment.PREFERRED
            );
            for (int i = 0; i < pairs && oneLine; i++) {
                numbers &= content + widest + 2 + left - points[i] + rests[i] <= max;
                aligned &= content + widest + 2 + rests[i] <= max;
                unaligned &= content + keyWidths[i] + 2 + rests[i] <= max;
            }
            this.numeric = numbers;
            this.shifts = new int[pairs];
            for (int i = 0; i < pairs && numbers; i++) {
                shifts[i] = left - points[i];
            }
            int[] moves = new int[pairs];
            int column = 0;
            for (int i = 0; i < pairs; i++) {
                moves[i] = keyLeft - keyPoints[i];
                column = Math.max(column, moves[i] + keyWidths[i]);
            }
            keyNumbers &= aligned;
            for (int i = 0; i < pairs && keyNumbers; i++) {
                keyNumbers = content + column + 2 + shifts[i] + rests[i] <= max;
            }
            this.numericKeys = keyNumbers;
            this.keyShifts = keyNumbers ? moves : new int[pairs];
            this.keyColumn = keyNumbers ? column : widest;
            this.form = aligned ? Form.ALIGNED : unaligned ? Form.UNALIGNED : Form.SPLIT;
        }

        /**
         * The layout the list takes.
         *
         * @return the form
         */
        Form form() {
            return form;
        }

        /**
         * The number of pairs.
         *
         * @return the number
         */
        int pairs() {
            return pairs;
        }

        /**
         * Whether the keys are aligned as numbers, each moved right in the keys' column as its value requires: their
         * lines' indentation is this rule's, not the block layout rules'.
         *
         * @return whether they are
         */
        boolean numericKeys() {
            return numericKeys;
        }

        /**
         * A pair's key.
         *
         * @param i the pair's index
         *
         * @return its first and last token
         */
        Token[] key(int i) {
            return list.elements().get(start + 2 * i);
        }

        /**
         * A pair's value.
         *
         * @param i the pair's index
         *
         * @return its first and last token
         */
        Token[] value(int i) {
            return list.elements().get(start + 2 * i + 1);
        }

        /**
         * The comma after a pair's key.
         *
         * @param i the pair's index
         */
        private Token keyComma(int i) {
            return list.commas().get(start + 2 * i);
        }

        /**
         * The comma after a pair's value, which every pair but the last has.
         *
         * @param i the pair's index
         */
        private Token valueComma(int i) {
            return list.commas().get(start + 2 * i + 1);
        }

        /**
         * The spaces between a key's comma and its value when the pair shares a line.
         *
         * @param i the pair's index
         */
        private String padding(int i) {
            return form == Form.ALIGNED ? " ".repeat(keyColumn - keyShifts[i] - keyWidths[i] + 1 + shifts[i]) : " ";
        }

        /**
         * The indentation of a pair's key, in columns: the keys' indentation, and for a number the spaces that align
         * it.
         *
         * @param i the pair's index
         */
        private int keyIndentation(int i) {
            return content + keyShifts[i];
        }

        /**
         * Whether a key that begins its line is indented as aligned numbers require; any indentation otherwise, which
         * the block layout rules judge.
         *
         * @param i the pair's index
         */
        private boolean keyIndented(int i) {
            Layout.Line line = layout.lineOf(key(i)[0]);
            return !numericKeys || layout.width(line.indentation()) == keyIndentation(i);
        }

        /**
         * Whether the pair at an index is laid out as the list's form requires.
         *
         * @param i the pair's index
         */
        private boolean valid(int i) {
            Token[] key = key(i);
            Token[] value = value(i);
            if (
                !layout.startsLine(key[0]) || !keyIndented(i) || lineBreak(key[1], keyComma(i))
                || i < pairs - 1 && lineBreak(value[1], valueComma(i))
            ) {
                return false;
            }
            if (form == Form.SPLIT) {
                return layout.startsLine(value[0]);
            }
            return layout.text().substring(keyComma(i).end(), value[0].start()).equals(padding(i));
        }

        /**
         * Whether every pair shares a line with its value, the values not aligned as required: a finding of alignment
         * only.
         */
        private boolean onlyAlignment() {
            for (int i = 0; i < pairs; i++) {
                Token[] key = key(i);
                Token[] value = value(i);
                if (
                    !layout.startsLine(key[0]) || !keyIndented(i) || layout.lineOf(keyComma(i)) != layout.lineOf(
                        value[0]
                    )
                    || layout.lineOf(key[1]) != layout.lineOf(value[0])
                ) {
                    return false;
                }
            }
            return true;
        }

        /**
         * The finding for the list, with the edits that put it in its layout, or {@code null} when it is laid out so.
         */
        Violation violation() {
            int invalid = -1;
            for (int i = 0; i < pairs && invalid < 0; i++) {
                if (!valid(i)) {
                    invalid = i;
                }
            }
            if (invalid < 0) {
                return null;
            }
            String terminator = layout.model().lineTerminatorAt(list.opener().start());
            String valueIndentation = layout.indentation(content + layout.config().unitWidth());
            List<Edit> edits = new ArrayList<>();
            boolean repairable = true;
            for (int i = 0; i < pairs; i++) {
                Token[] key = key(i);
                Token[] value = value(i);
                Token before = i > 0 ? valueComma(i - 1) : start > 0 ? list.commas().get(start - 1) : list.opener();
                Layout.Line keyLine = layout.lineOf(key[0]);
                boolean aligned = keyIndented(i);
                if (!layout.startsLine(key[0]) || !aligned && !keyLine.codeStarts()) {
                    edits.add(breakBefore(before, key[0], terminator + layout.indentation(keyIndentation(i))));
                } else if (!aligned) {
                    edits.add(new Edit(keyLine.start(), key[0].start(), layout.indentation(keyIndentation(i))));
                }
                repairable &= joinComma(key[1], keyComma(i), edits);
                if (form != Form.SPLIT) {
                    String padding = padding(i);
                    if (!layout.text().substring(keyComma(i).end(), value[0].start()).equals(padding)) {
                        edits.add(new Edit(keyComma(i).end(), value[0].start(), padding));
                    }
                } else if (!layout.startsLine(value[0])) {
                    edits.add(breakBefore(keyComma(i), value[0], terminator + valueIndentation));
                }
                if (i < pairs - 1) {
                    repairable &= joinComma(value[1], valueComma(i), edits);
                }
            }
            Token start = key(invalid)[0];
            Token end = value(invalid)[1];
            String message = switch (form) {
                case ALIGNED -> !onlyAlignment()
                    ? "When a key-value list spans lines, each pair is on a line of its own, with the values aligned"
                    : numeric || numericKeys
                    ? "The numbers of a key-value list with a pair on each line are aligned on their decimal points, "
                    + "or on the right for integers, the values aligned after its longest key"
                    : "The values of a key-value list with a pair on each line are aligned after its longest key";

                case UNALIGNED -> "When a key-value list spans lines, each pair is on a line of its own; "
                    + "aligned values would not fit";

                case SPLIT -> "The pairs of this key-value list do not all fit on lines of their own, so each key "
                    + "and each value is on a line of its own, the value one unit deeper";
            };
            return (
                repairable
                ? Violation.repairable(layout, LAYOUT, start.start(), end.end(), message, edits)
                : Violation.unrepairable(layout, LAYOUT, start.start(), end.end(), message)
            );
        }

        /**
         * Starts an element on its own line. A comment ending before it stays with the preceding separator,
         * even if the comment spans lines.
         *
         * @param previous the separator or opening delimiter
         * @param element the first token of the element
         * @param lineStart the line separator and indentation to insert
         *
         * @return the edit after the last intervening comment or the preceding token
         */
        private Edit breakBefore(Token previous, Token element, String lineStart) {
            int offset = previous.end();
            for (int i = previous.index() + 1; i < element.index(); i++) {
                Token token = layout.model().tokens().get(i);
                if (token.kind().isComment()) {
                    offset = token.end();
                }
            }
            return new Edit(offset, element.start(), lineStart);
        }

        /**
         * Moves a comma that begins a line to the end of the element before it. A comment between them is in the way.
         *
         * @param element the element's last token
         * @param comma the comma after it
         * @param edits the edits to add to
         *
         * @return whether the comma ends the element's line once the edits apply
         */
        private boolean joinComma(Token element, Token comma, List<Edit> edits) {
            if (!lineBreak(element, comma)) {
                return true;
            }
            if (hasComment(element, comma)) {
                return false;
            }
            edits.add(new Edit(element.end(), comma.start(), ""));
            return true;
        }

        /**
         * The width of what follows a pair's value on its line once the pair has a line of its own: its comma and the
         * comments after it on that line.
         *
         * @param i the pair's index
         */
        private int suffix(int i) {
            Token value = value(i)[1];
            Token trailing = layout.next(value);
            Token from = value;
            if (i < pairs - 1) {
                from = valueComma(i);
            } else if (trailing != list.block().close()) {
                // Invariant: A paired list skips its trailing separator. With a different suffix, keep the
                // value as the width anchor.
                assert trailing.value().equals(",") : "Only a comma may precede the closer after the final value";
                from = trailing;
            }
            Token to = i < pairs - 1 ? key(i + 1)[0] : list.block().close();
            int end = from.end();
            for (int k = from.index() + 1; k < to.index(); k++) {
                Token between = layout.model().tokens().get(k);
                if (between.kind() == TokenKind.LINE_TERMINATOR || between.kind().isComment() && breaks(between)) {
                    break;
                }
                if (between.kind().isComment()) {
                    end = between.end();
                }
            }
            return (from != value ? 1 : 0) + (end > from.end() ? width(from.end(), end) : 0);
        }

        /**
         * The width of text on one line, in columns.
         *
         * @param start the text's start offset
         * @param end the text's end offset
         */
        private int width(int start, int end) {
            return layout.visualColumn(end) - layout.visualColumn(start);
        }

        /**
         * Whether the tokens from one to another, inclusive, lie on one line.
         *
         * @param first the first token
         * @param last the last token
         */
        private boolean withinLine(Token first, Token last) {
            for (int k = first.index(); k <= last.index(); k++) {
                Token token = layout.model().tokens().get(k);
                if (token.kind() == TokenKind.LINE_TERMINATOR || breaks(token)) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Whether a line ends between two tokens.
         *
         * @param from the earlier token
         * @param to the later token
         */
        private boolean lineBreak(Token from, Token to) {
            for (int k = from.index() + 1; k < to.index(); k++) {
                Token token = layout.model().tokens().get(k);
                if (token.kind() == TokenKind.LINE_TERMINATOR || token.kind().isComment() && breaks(token)) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Whether a comment lies between two tokens.
         *
         * @param from the earlier token
         * @param to the later token
         */
        private boolean hasComment(Token from, Token to) {
            for (int k = from.index() + 1; k < to.index(); k++) {
                if (layout.model().tokens().get(k).kind().isComment()) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Whether a token's text holds a line break, as a text block or a block comment may.
         *
         * @param token the token
         */
        private static boolean breaks(Token token) {
            return token.text().indexOf('\n') >= 0 || token.text().indexOf('\r') >= 0;
        }
    }
}
