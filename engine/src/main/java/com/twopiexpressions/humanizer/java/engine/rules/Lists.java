// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.CaseTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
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
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * The list rules of slice E4: one element per line in a list whose elements span lines (guideline 4), the layouts
 * of key-value lists such as the arguments of {@code Map.of}, packed lists and their numeric alignment (guideline 11),
 * and one statement per line.
 */
public final class Lists {

    /**
     * When a list's elements span lines, each element starts its own line and each separator ends its line
     * (guideline 4).
     */
    public static final String ELEMENT_LINE = "list-element-line";

    /**
     * The numbers of a packed list, or of a list with one on each line, are aligned in columns (guideline 11).
     */
    public static final String ALIGNMENT = "numeric-alignment";

    /**
     * Two statements, members, or imports do not share a line.
     */
    public static final String STATEMENT_LINE = "statement-per-line";

    /**
     * An array initializer or a list of enum constants ends with a comma when its closing marker begins its line, or
     * never, or either, as configured.
     */
    public static final String TRAILING_COMMA = "trailing-comma";

    /**
     * The fewest elements a packed list has.
     */
    static final int PACKED_MINIMUM = 6;

    /**
     * The kinds of elements whose members or statements each start their own line.
     */
    private static final Set<Tree.Kind> CONTAINERS = EnumSet.of(
        Tree.Kind.BLOCK,
        Tree.Kind.CLASS,
        Tree.Kind.INTERFACE,
        Tree.Kind.ENUM,
        Tree.Kind.RECORD,
        Tree.Kind.ANNOTATION_TYPE,
        Tree.Kind.COMPILATION_UNIT,
        Tree.Kind.CASE
    );

    /**
     * The kinds of number literals, whose packed lists are aligned.
     */
    static final Set<Tree.Kind> NUMBERS = EnumSet.of(
        Tree.Kind.INT_LITERAL, Tree.Kind.LONG_LITERAL, Tree.Kind.FLOAT_LITERAL, Tree.Kind.DOUBLE_LITERAL
    );

    /**
     * Not instantiable: static members only.
     */
    private Lists() {
        // Static members only.
    }

    /**
     * The rules, in order.
     *
     * @return the rules
     */
    public static List<Rule> rules() {
        return List.of(
            rule(STATEMENT_LINE, Lists::statements),
            rule(ELEMENT_LINE, Lists::elements),
            rule(KeyValuePairs.LAYOUT, KeyValuePairs::violations),
            rule(ALIGNMENT, Lists::alignment),
            rule(TRAILING_COMMA, Lists::trailingCommas)
        );
    }

    /**
     * A list: elements separated at the list's level, after an opener.
     *
     * @param block
     *     the brackets of a bracketed list, or {@code null} for a list without brackets
     *
     * @param opener
     *     what the list follows: its opening bracket, the body brace of enum constants, or the keyword of an
     *     {@code implements}, {@code extends}, {@code permits}, or {@code throws} list
     *
     * @param elements
     *     each element's first and last token
     *
     * @param commas
     *     the separators: commas, or the semicolons between resources
     */
    record ListOf(Layout.Block block, Token opener, List<Token[]> elements, List<Token> commas) {

        /**
         * Whether the elements span lines (guideline 4): the first begins on another line than the last ends. All
         * elements on one line after a break that follows the opener, the compact form of guideline 5, do not.
         *
         * @param layout the file's layout
         */
        boolean spans(Layout layout) {
            return elements.size() > 1 && line(layout, elements.get(0)[0]) != line(
                layout, elements.get(elements.size() - 1)[1]
            );
        }

        /**
         * Many short elements, several to a line, such as a lookup table. A key-value list is never packed: its pairs
         * have layouts of their own.
         *
         * @param layout the file's layout
         */
        boolean packed(Layout layout) {
            if (elements.size() < PACKED_MINIMUM || KeyValuePairs.isPairList(layout, this)) {
                return false;
            }
            boolean several = false;
            for (int i = 0; i < elements.size(); i++) {
                Token[] element = elements.get(i);
                if (
                    layout.next(element[0]) != element[1] && element[0] != element[1] && !element[0].value().equals("-")
                ) {
                    return false;
                }
                if (i > 0 && line(layout, element[0]) == line(layout, elements.get(i - 1)[1])) {
                    several = true;
                }
            }
            return several;
        }

        /**
         * The line a token is on.
         *
         * @param layout the file's layout
         * @param token the token
         *
         * @return its line number
         */
        private static int line(Layout layout, Token token) {
            return layout.lineOf(token).number();
        }
    }

    /**
     * The lists of a layout. Bracketed: arguments, parameters, array initializers, type arguments and parameters,
     * annotation arguments, record components, and resources. Without brackets: enum constants, and the types after
     * {@code implements}, {@code extends}, {@code permits}, and {@code throws}. A separator before the closing bracket,
     * such as the trailing comma of an array initializer, separates nothing, and belongs to no element.
     *
     * @param layout the file's layout
     */
    static List<ListOf> lists(Layout layout) {
        Structure structure = new Structure(layout);
        List<ListOf> lists = new ArrayList<>();
        for (Layout.Block block : layout.blocks()) {
            if (!isList(block.open())) {
                continue;
            }
            String separator = block.open().owner().kind() == Tree.Kind.TRY ? ";" : ",";
            List<Token[]> elements = new ArrayList<>();
            List<Token> commas = new ArrayList<>();
            Token first = null;
            Token last = null;
            for (
                Token token = layout.next(block.open()); token != block.close(); token = layout.next(token)
            ) {
                // Invariant: The closer came from this same token sequence. An incomplete sequence would need to reject
                // the list.
                assert token != null : "A paired list reaches its closer before the token sequence ends";
                if (
                    token.value().equals(separator) && structure.block(token) == block && layout.next(
                        token
                    ) == block.close()
                ) {
                    continue;
                }
                if (token.value().equals(separator) && structure.block(token) == block) {
                    // Defensive decision: Do not invent an item before a separator.
                    if (first == null) {
                        // Unreachable defensive path: The paired list grammar consumes an item before each separator.
                        commas.add(token);
                        continue;
                    }
                    elements.add(new Token[] { first, last });
                    commas.add(token);
                    first = null;
                    continue;
                }
                if (first == null) {
                    first = token;
                }
                last = token;
            }
            if (first != null) {
                elements.add(new Token[] { first, last });
            }
            lists.add(new ListOf(block, block.open(), elements, commas));
        }
        unbracketed(layout, layout.model().root(), lists);
        return lists;
    }

    /**
     * The lists without brackets: enum constants, and the type lists of declarations.
     *
     * @param layout the file's layout
     * @param element the element
     * @param lists the file's lists
     */
    private static void unbracketed(Layout layout, Element element, List<ListOf> lists) {
        Tree tree = element.tree();
        if (tree instanceof ClassTree type) {
            typeList(layout, type.getImplementsClause(), lists);
            if (type.getExtendsClause() != null) {
                typeList(layout, List.of(type.getExtendsClause()), lists);
            }
            typeList(layout, type.getPermitsClause(), lists);
            if (element.kind() == Tree.Kind.ENUM) {
                enumConstants(layout, element, lists);
            }
        } else if (tree instanceof MethodTree method) {
            typeList(layout, method.getThrows(), lists);
        }
        for (Element child : element.children()) {
            unbracketed(layout, child, lists);
        }
    }

    /**
     * Adds the list of types of an {@code implements}, {@code extends}, {@code permits}, or {@code throws} clause,
     * whose opener is the keyword before the first type.
     *
     * @param layout the file's layout
     * @param types the clause's types
     * @param lists the lists to add to
     */
    private static void typeList(Layout layout, List<? extends Tree> types, List<ListOf> lists) {
        // Defensive decision: An alternate provider may omit the clause instead of returning a list.
        if (types == null) {
            // Unreachable defensive path: javac represents every absent type clause with an empty list.
            return;
        }
        if (types.isEmpty()) {
            return;
        }
        List<Token[]> elements = new ArrayList<>();
        List<Token> commas = new ArrayList<>();
        for (Tree type : types) {
            Token last = layout.model().lastToken(type);
            elements.add(new Token[] { layout.model().firstToken(type), last });
            Token next = layout.next(last);
            // Invariant: A written clause is followed by a body, a terminator, or another clause. A list at EOF
            // would need to stop before looking for a separator.
            assert next != null : "The type clause has a significant boundary";
            if (next.value().equals(",")) {
                // Defensive decision: Keep separators only between actual clause elements.
                if (type == types.get(types.size() - 1)) {
                    // Unreachable defensive path: The type clause grammar disallows a trailing comma.
                    continue;
                }
                commas.add(next);
            }
        }
        Token keyword = layout.previous(elements.get(0)[0]);
        // Defensive decision: A list without a verified lead must not anchor edits.
        if (keyword == null || keyword.role() != Role.KEYWORD) {
            // Unreachable defensive path: The grammar consumes the clause keyword immediately before the types.
            return;
        }
        lists.add(new ListOf(null, keyword, elements, commas));
    }

    /**
     * The constants of an enum: its variables before the semicolon that ends them, or all of them when none does.
     *
     * @param layout the file's layout
     * @param enumElement the enum's element
     * @param lists the file's lists
     */
    private static void enumConstants(Layout layout, Element enumElement, List<ListOf> lists) {
        Token end = null;
        for (Token token : enumElement.tokens()) {
            // Invariant: GapParser indexes tokens by owner. A mixed index would need to skip a nested owner's
            // semicolon.
            assert token.owner() == enumElement : "The enum token index contains only enum-owned tokens";
            if (token.value().equals(";")) {
                end = token;
                break;
            }
        }
        List<Token[]> elements = new ArrayList<>();
        List<Token> commas = new ArrayList<>();
        for (Element child : enumElement.children()) {
            Token first = layout.model().firstToken(child.tree());
            if (child.kind() != Tree.Kind.VARIABLE || end != null && first.start() > end.start()) {
                continue;
            }
            Token last = layout.model().lastToken(child.tree());
            // Defensive decision: An alternate parser may include the separator in the constant's span.
            if (last.value().equals(",")) {
                // Unreachable defensive path: javac seals the constant span before consuming its comma.
                commas.add(last);
                last = layout.previous(last);
            } else {
                Token next = layout.next(last);
                // Invariant: The enum body supplies a closing brace or member separator. A partial extent would
                // have to omit a comma edit if its successor were missing.
                assert next != null : "A constant has a later enum boundary";
                if (next.value().equals(",")) {
                    commas.add(next);
                }
            }
            elements.add(new Token[] { first, last });
        }
        if (elements.isEmpty()) {
            return;
        }
        if (commas.size() == elements.size()) {
            commas.remove(commas.size() - 1);
        }
        Token open = layout.previous(elements.get(0)[0]);
        // Defensive decision: Decline comma edits if the list cannot be anchored to its own enum opener.
        if (open == null || !open.value().equals("{")) {
            // Unreachable defensive path: The first written constant directly follows the enum body opener.
            return;
        }
        lists.add(new ListOf(null, open, elements, commas));
    }

    /**
     * Whether a bracket opens a list, rather than a block of statements, a condition, or a group.
     *
     * @param open the opening bracket
     *
     * @return whether it opens a list
     */
    private static boolean isList(Token open) {
        Tree.Kind kind = open.owner().kind();
        switch (open.value()) {
            case "(":
                return (
                    kind == Tree.Kind.METHOD_INVOCATION || kind == Tree.Kind.NEW_CLASS || kind == Tree.Kind.METHOD
                    || kind == Tree.Kind.LAMBDA_EXPRESSION || kind == Tree.Kind.ANNOTATION
                    || kind == Tree.Kind.TYPE_ANNOTATION
                    || kind == Tree.Kind.RECORD || kind == Tree.Kind.TRY
                );
            case "{":
                return kind == Tree.Kind.NEW_ARRAY;
            case "<":
                return true;
            default:
                return false;
        }
    }

    /**
     * When a list's elements span lines, each element starts its own line, the first one too, and each separator ends
     * its line (guideline 4). Packed lists of many short elements are exempt (guideline 11), and so are the pairs of
     * key-value lists, which {@link KeyValuePairs} lays out; the elements before a list's pairs are judged here.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> elements(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (ListOf list : lists(layout)) {
            if (!list.spans(layout) || list.packed(layout)) {
                continue;
            }
            int pairStart = KeyValuePairs.pairStart(layout, list);
            int count = pairStart < 0 ? list.elements().size() : pairStart;
            String indentation = layout.indentation(
                layout.width(layout.lineOf(list.opener()).indentation()) + layout.config().unitWidth()
            );
            Token previous = list.opener();
            for (int i = 0; i < count; i++) {
                Token first = list.elements().get(i)[0];
                Token before = i == 0 ? previous : list.elements().get(i - 1)[1];
                if (layout.lineOf(first).number() == layout.lineOf(before).number()) {
                    Token after = layout.previous(first);
                    Edit edit = breakBefore(layout, after, first, indentation);
                    String message = "When a list's elements span lines, each element starts its own line";
                    violations.add(
                        edit == null
                        ? Violation.unrepairable(layout, ELEMENT_LINE, first.start(), first.end(), message)
                        : Violation.repairable(layout, ELEMENT_LINE, first.start(), first.end(), message, List.of(edit))
                    );
                }
            }
            for (Token comma : list.commas().subList(0, Math.min(count, list.commas().size()))) {
                if (layout.startsLine(comma)) {
                    Token previousToken = layout.previous(comma);
                    Token next = layout.next(comma);
                    String message = "When a list's elements span lines, each separator ends its line";
                    if (hasComment(layout, previousToken, next)) {
                        violations.add(
                            Violation.unrepairable(layout, ELEMENT_LINE, comma.start(), comma.end(), message)
                        );
                    } else {
                        String between = layout.text().substring(previousToken.end(), comma.start());
                        violations.add(Violation.repairable(
                            layout,
                            ELEMENT_LINE,
                            comma.start(),
                            comma.end(),
                            message,
                            List.of(new Edit(previousToken.end(), next.start(), "," + between))
                        ));
                    }
                }
            }
        }
        violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return violations;
    }

    /**
     * The numbers of a list are aligned in columns: on the decimal point, or on the right for integers, ignoring a type
     * suffix. It applies to a packed list whose rows each start a line, and to a list that spans lines with one number
     * on each line, and only when no row would then exceed the maximum line length. The rows keep the indentation that
     * puts the widest first number where it is, so alignment only ever adds indentation, which the block rule allows.
     *
     * @param layout the file's layout
     */
    private static List<Violation> alignment(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (ListOf list : lists(layout)) {
            List<Edit> edits = numberAlignment(layout, list);
            if (edits != null && !edits.isEmpty()) {
                Token first = list.elements().get(0)[0];
                String message = (
                    list.packed(layout)
                    ? "The numbers of a packed list are aligned in columns"
                    : "The numbers of a list with one on each line are aligned, on their decimal points, "
                    + "or on the right for integers"
                );
                violations.add(
                    Violation.repairable(layout, ALIGNMENT, first.start(), list.block().close().start(), message, edits)
                );
            }
        }
        return violations;
    }

    /**
     * The first tokens of the numbers that {@code numeric-alignment} aligns: their lines' indentation is that rule's,
     * not the block layout rules', when it is deeper than a block's content requires.
     *
     * @param layout the file's layout
     *
     * @return the tokens
     */
    static Set<Token> alignedNumbers(Layout layout) {
        Set<Token> starts = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ListOf list : lists(layout)) {
            if (numberAlignment(layout, list) != null) {
                for (Token[] element : list.elements()) {
                    starts.add(element[0]);
                }
            }
        }
        return starts;
    }

    /**
     * The edits that align the numbers of a list, none when they are aligned, or {@code null} when alignment does not
     * apply: numeric alignment is off, an element is not a number, the list holds a comment, a row does not start its
     * line, the list is neither packed nor one number per line, or an aligned row would not fit.
     *
     * @param layout the file's layout
     * @param list the list
     */
    private static List<Edit> numberAlignment(Layout layout, ListOf list) {
        if (
            !layout.config().numericAlignment() || list.block() == null || !allNumbers(layout, list)
            || hasComment(layout, list.block().open(), list.block().close())
        ) {
            return null;
        }
        boolean packed = list.packed(layout);
        if (!packed && (!list.spans(layout) || KeyValuePairs.isPairList(layout, list))) {
            return null;
        }
        List<List<Token[]>> rows = rows(layout, list);
        if (rows == null || !packed && rows.stream().anyMatch(row -> row.size() > 1)) {
            return null;
        }
        int columns = 0;
        for (List<Token[]> row : rows) {
            columns = Math.max(columns, row.size());
        }
        int[] left = new int[columns];
        int[] right = new int[columns];
        for (List<Token[]> row : rows) {
            for (int j = 0; j < row.size(); j++) {
                String text = text(layout, row.get(j));
                int point = alignmentPoint(text);
                left[j] = Math.max(left[j], point);
                right[j] = Math.max(right[j], text.length() - point);
            }
        }
        int base = 0;
        for (List<Token[]> row : rows) {
            Token first = row.get(0)[0];
            base = Math.max(
                base, layout.visualColumn(first.start()) - (left[0] - alignmentPoint(text(layout, row.get(0))))
            );
        }
        List<Edit> edits = new ArrayList<>();
        for (List<Token[]> row : rows) {
            StringBuilder aligned = new StringBuilder();
            for (int j = 0; j < row.size(); j++) {
                String text = text(layout, row.get(j));
                int point = alignmentPoint(text);
                if (j > 0) {
                    aligned.append(", ").append(
                        " ".repeat(
                            right[j - 1] - (
                                text(layout, row.get(j - 1)).length() - alignmentPoint(text(layout, row.get(j - 1)))
                            )
                        )
                    );
                }
                aligned.append(" ".repeat(left[j] - point)).append(text);
            }
            Token end = row.get(row.size() - 1)[1];
            Layout.Line line = layout.lineOf(row.get(0)[0]);
            String rowText = layout.indentation(base) + aligned;
            String current = layout.text().substring(line.start(), end.end());
            if (layout.width(layout.indentation(base)) + aligned.length() + 1 > layout.config().maxLineLength()) {
                return null;
            }
            if (!current.equals(rowText)) {
                edits.add(new Edit(line.start(), end.end(), rowText));
            }
        }
        return edits;
    }

    /**
     * The trailing comma of the lists that Java lets end with one: array initializers, also as an annotation's value,
     * and enum constants. When required, the default, a list whose closing marker begins its line ends with a comma,
     * so that an element added after the last one changes no line but its own; a list on one line, and enum constants
     * whose semicolon follows the last one on its line, are not judged, and neither is a list whose last element closes
     * a block opened on the list's opening line, whose markers close together without a comma (guideline 3). When
     * forbidden, no such list ends with a comma.
     *
     * @param layout the file's layout
     */
    private static List<Violation> trailingCommas(Layout layout) {
        Configuration.TrailingCommas mode = layout.config().trailingCommas();
        if (mode == Configuration.TrailingCommas.ANY) {
            return List.of();
        }
        List<Violation> violations = new ArrayList<>();
        for (ListOf list : lists(layout)) {
            if (list.elements().isEmpty() || !takesTrailingComma(list)) {
                continue;
            }
            Token last = list.elements().get(list.elements().size() - 1)[1];
            Token after = layout.next(last);
            // Defensive decision: A truncated representation cannot supply a comma boundary.
            if (after == null) {
                // Unreachable defensive path: The final array or enum item has a later significant boundary.
                continue;
            }
            Token comma = after.value().equals(",") ? after : null;
            Token close = comma == null ? after : layout.next(comma);
            // Defensive decision: The builder supplies a closer. If the list becomes incomplete, stop before changing a
            // comma.
            if (close == null) {
                // Unreachable defensive path: A validated array or enum list has its closer after any trailing comma.
                continue;
            }
            if (mode == Configuration.TrailingCommas.FORBIDDEN) {
                if (comma != null) {
                    violations.add(Violation.repairable(
                        layout,
                        TRAILING_COMMA,
                        comma.start(),
                        comma.end(),
                        "A list does not end with a comma",
                        List.of(new Edit(comma.start(), comma.end(), ""))
                    ));
                }
                continue;
            }
            Layout.Block closed = layout.closed(last);
            if (
                comma != null || !layout.startsLine(close)
                || closed != null && closed.openLine() == layout.lineOf(list.opener()).number()
            ) {
                continue;
            }
            violations.add(Violation.repairable(
                layout,
                TRAILING_COMMA,
                last.start(),
                last.end(),
                "When a list's closing marker begins its line, its last element is followed by a comma",
                List.of(Edit.insert(last.end(), ","))
            ));
        }
        return violations;
    }

    /**
     * Whether a list may end with a comma: an array initializer, or a list of enum constants.
     *
     * @param list the list
     */
    private static boolean takesTrailingComma(ListOf list) {
        Tree.Kind owner = list.opener().owner().kind();
        if (!list.opener().value().equals("{")) {
            return false;
        }
        Tree.Kind expected = list.block() == null ? Tree.Kind.ENUM : Tree.Kind.NEW_ARRAY;
        // Defensive decision: Keep the comma restriction if list construction admits more brace owners.
        if (owner != expected) {
            // Unreachable defensive path: Only arrays give paired brace lists, and only enums give unpaired ones.
            return false;
        }
        return true;
    }

    /**
     * The rows of a packed list, or {@code null} when a row does not start its line.
     *
     * @param layout the file's layout
     * @param list the list
     */
    private static List<List<Token[]>> rows(Layout layout, ListOf list) {
        List<List<Token[]>> rows = new ArrayList<>();
        int line = -1;
        for (Token[] element : list.elements()) {
            int number = layout.lineOf(element[0]).number();
            if (number != line) {
                if (!layout.startsLine(element[0])) {
                    return null;
                }
                rows.add(new ArrayList<>());
                line = number;
            }
            rows.get(rows.size() - 1).add(element);
        }
        return rows;
    }

    /**
     * Whether every element of a list is a number literal, possibly negative.
     *
     * @param layout the file's layout
     * @param list the list
     *
     * @return whether all are numbers
     */
    private static boolean allNumbers(Layout layout, ListOf list) {
        for (Token[] element : list.elements()) {
            if (!isNumber(layout, element)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether an element is a number literal, possibly negative: one literal token, or a minus and one.
     *
     * @param layout the file's layout
     * @param element the element's first and last tokens
     *
     * @return whether it is a number
     */
    static boolean isNumber(Layout layout, Token[] element) {
        return (
            NUMBERS.contains(element[1].owner().kind())
            && (element[0] == element[1] || element[0].value().equals("-") && layout.next(element[0]) == element[1])
        );
    }

    /**
     * An element's text.
     *
     * @param layout the file's layout
     * @param element the element's first and last tokens
     *
     * @return its text
     */
    static String text(Layout layout, Token[] element) {
        return layout.text().substring(element[0].start(), element[1].end());
    }

    /**
     * The characters before the alignment point: the decimal point, or the end of the digits before a suffix.
     *
     * @param number the number
     */
    static int alignmentPoint(String number) {
        int point = number.indexOf('.');
        if (point >= 0) {
            return point;
        }
        int end = number.length();
        char suffix = Character.toLowerCase(number.charAt(end - 1));
        if (suffix == 'l') {
            return end - 1;
        }
        if (suffix == 'f' || suffix == 'd') {
            int start = number.startsWith("-") ? 1 : 0;
            boolean hex = number.regionMatches(true, start, "0x", 0, 2);
            if (!hex || number.indexOf('p') >= 0 || number.indexOf('P') >= 0) {
                return end - 1;
            }
        }
        return end;
    }

    /**
     * Two statements, members, or imports of one container do not share a line.
     *
     * @param layout the file's layout
     */
    private static List<Violation> statements(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        collect(layout, new Structure(layout), layout.model().root(), violations);
        violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return violations;
    }

    /**
     * Collects the statement-per-line findings of an element and of the elements inside it.
     *
     * @param layout the file's layout
     * @param structure the structure of the file's blocks
     * @param element the element to look in
     * @param violations the violations to add to
     */
    private static void collect(Layout layout, Structure structure, Element element, List<Violation> violations) {
        if (CONTAINERS.contains(element.kind())) {
            Token[] braces = oneLineBraces(layout, element);
            List<Element> items = new ArrayList<>();
            for (Element child : element.children()) {
                if (isItem(child)) {
                    items.add(child);
                }
            }
            if (braces != null && items.size() > 1) {
                if (!oneLineBodyAllowed(layout, structure, braces)) {
                    violations.add(expand(layout, braces, items));
                }
                items.clear();
            }
            Token previousLast = null;
            for (Element child : items) {
                Token first = layout.model().firstToken(child.tree());
                if (previousLast != null && layout.lineOf(first).number() == layout.lineOf(previousLast).number()) {
                    // Invariant: Spans.nest rejects overlapping siblings. An overlap would have to suppress this
                    // split.
                    assert previousLast.end() <= first.start() : "Sibling statement tokens do not overlap";
                    Edit edit = breakBefore(
                        layout, layout.previous(first), first, layout.lineOf(previousLast).indentation()
                    );
                    String message = "Each statement, member, or import starts its own line";
                    violations.add(
                        edit == null
                        ? Violation.unrepairable(layout, STATEMENT_LINE, first.start(), first.end(), message)
                        : Violation.repairable(
                            layout, STATEMENT_LINE, first.start(), first.end(), message, List.of(edit)
                        )
                    );
                }
                previousLast = layout.model().lastToken(child.tree());
            }
        }
        for (Element child : element.children()) {
            collect(layout, structure, child, violations);
        }
    }

    /**
     * Whether an element is an item that starts its own line: a statement, a member, or an import.
     *
     * @param element the element
     *
     * @return whether it is
     */
    private static boolean isItem(Element element) {
        Tree.Kind kind = element.kind();
        // Invariant: The statement walk passes children only. A parentless variable would not be a member of a
        // container.
        assert element.parent() != null : "An item considered for statement splitting has a parent";
        if (element.parent().tree() instanceof CaseTree kase) {
            // javac represents case labels differently across JDKs. The body accessors also exclude guards.
            final List<? extends Tree> statements = kase.getStatements();
            return statements == null ? kase.getBody() == element.tree() : statements.contains(element.tree());
        }
        if (kind == Tree.Kind.VARIABLE) {
            return element.parent().kind() != Tree.Kind.RECORD && element.parent().kind() != Tree.Kind.ENUM;
        }
        if (
            kind == Tree.Kind.MODIFIERS || kind == Tree.Kind.TYPE_PARAMETER || kind == Tree.Kind.IDENTIFIER
            || kind == Tree.Kind.MEMBER_SELECT || kind == Tree.Kind.PARAMETERIZED_TYPE
        ) {
            return false;
        }
        // Defensive decision: A future grammar's unwrapped pattern or annotation must stay with its declaration.
        if (kind == Tree.Kind.ANNOTATION || kind.name().endsWith("PATTERN")) {
            // Unreachable defensive path: Annotations belong to headers and javac wraps patterns in case labels.
            return false;
        }
        return true;
    }

    /**
     * The braces of a body written on one line, such as <code>{ a(); b(); }</code>, or {@code null}.
     *
     * @param layout the file's layout
     * @param container the container
     */
    private static Token[] oneLineBraces(Layout layout, Element container) {
        Token open = null;
        Token close = null;
        for (Token token : container.tokens()) {
            // Invariant: The token index belongs to this container. Otherwise a nested body's braces would need to be
            // skipped.
            assert token.owner() == container : "Body markers come from their own container's token index";
            if (token.value().equals("{")) {
                // Invariant: The container grammar gives its left brace the opening role. Other roles would
                // need to be skipped.
                assert token.role() == Role.OPEN : "A body brace opens its container";
                // Defensive decision: Keep the first opener if a container ever owns several pairs.
                if (open != null) {
                    // Unreachable defensive path: Each container grammar owns a single pair, or none.
                    continue;
                }
                open = token;
            } else if (token.value().equals("}")) {
                // Invariant: The container grammar assigns this role. A non-closing token would be ignored.
                assert token.role() == Role.CLOSE : "A right body brace closes its container";
                close = token;
            }
        }
        if (open == null) {
            return null;
        }
        // Defensive decision: Refuse expansion if the body lacks a closing marker.
        if (close == null) {
            // Unreachable defensive path: A grammar that assigns a container an opener also assigns its closer.
            return null;
        }
        if (layout.lineOf(open) != layout.lineOf(close)) {
            return null;
        }
        return new Token[] { open, close };
    }

    /**
     * Whether a body written on one line may hold several statements or members: only when everything fits on that
     * line, including the statement or declaration the body belongs to. Annotations on the lines before a declaration
     * do not count. The statement is the outermost one: for the body of a lambda that is an argument, it is the
     * statement that holds the call.
     *
     * @param layout the file's layout
     * @param structure the structure of the file's blocks
     * @param braces the braces
     */
    private static boolean oneLineBodyAllowed(Layout layout, Structure structure, Token[] braces) {
        Layout.Line line = layout.lineOf(braces[0]);
        if (layout.length(line) > layout.config().maxLineLength()) {
            return false;
        }
        Token token = braces[0];
        Structure.Place place = structure.place(token);
        while (place.block() != null && !isBody(place.block().open())) {
            token = place.block().open();
            place = structure.place(token);
        }
        Token unitFirst = place.unitFirst();
        for (Token t = unitFirst; ; t = layout.next(t)) {
            // Invariant: The unit starts at or before its opener. An interrupted walk would need to refuse the one-line
            // body.
            assert t != null : "The unit token sequence reaches the body's opening line";
            if (layout.lineOf(t) == line) {
                break;
            }
            if (!inDeclarationAnnotation(t)) {
                return false;
            }
        }
        for (Token t = line.last(); t != null; t = layout.next(t)) {
            if (layout.lineOf(t) == line) {
                continue;
            }
            return structure.place(t).unitFirst() != unitFirst;
        }
        return true;
    }

    /**
     * Whether a brace opens a body rather than an array initializer.
     *
     * @param open the brace
     *
     * @return whether it opens a body
     */
    private static boolean isBody(Token open) {
        return open.value().equals("{") && open.owner().kind() != Tree.Kind.NEW_ARRAY;
    }

    /**
     * Whether a token lies inside an annotation of a declaration, where a one-line body cannot occur.
     *
     * @param token the token
     *
     * @return whether it does
     */
    private static boolean inDeclarationAnnotation(Token token) {
        for (Element up = token.owner(); up != null; up = up.parent()) {
            if (up.kind() == Tree.Kind.ANNOTATION) {
                // Invariant: Span nesting parents annotations. An orphan could not qualify as a declaration modifier.
                assert up.parent() != null : "A positioned annotation has an enclosing element";
                return up.parent().kind() == Tree.Kind.MODIFIERS;
            }
        }
        return false;
    }

    /**
     * The repair of a body written on one line that may not stay so: its opening brace ends its line, each statement
     * or member starts a line, and its closing brace starts a line at the indentation of the line that opens it.
     *
     * @param layout the file's layout
     * @param braces the braces
     * @param items the items
     */
    private static Violation expand(Layout layout, Token[] braces, List<Element> items) {
        String message = "A body on one line holds several statements only when its whole statement fits on the line";
        Layout.Line line = layout.lineOf(braces[0]);
        String terminator = layout.model().lineTerminatorAt(line.start());
        String inner = layout.indentation(layout.width(line.indentation()) + layout.config().unitWidth());
        List<Edit> edits = new ArrayList<>();
        for (Element item : items) {
            Token first = layout.model().firstToken(item.tree());
            int at = breakAfter(layout, layout.previous(first), first);
            if (at >= 0) {
                edits.add(new Edit(at, first.start(), terminator + inner));
            }
        }
        int at = breakAfter(layout, layout.previous(braces[1]), braces[1]);
        if (at >= 0) {
            edits.add(new Edit(at, braces[1].start(), terminator + line.indentation()));
        }
        Token second = layout.model().firstToken(items.get(1).tree());
        return (
            edits.isEmpty()
            ? Violation.unrepairable(layout, STATEMENT_LINE, second.start(), second.end(), message)
            : Violation.repairable(layout, STATEMENT_LINE, second.start(), second.end(), message, edits)
        );
    }

    /**
     * A line break with indentation before a token. A comment between it and the token before stays on the earlier
     * line, so the break follows the comment. {@code null} when a line already ends between them.
     *
     * @param layout the file's layout
     * @param previous the token before
     * @param token the token
     * @param indentation the indentation to give the new line
     */
    private static Edit breakBefore(Layout layout, Token previous, Token token, String indentation) {
        int at = breakAfter(layout, previous, token);
        return at < 0 ? null : new Edit(
            at, token.start(), layout.model().lineTerminatorAt(previous.start()) + indentation
        );
    }

    /**
     * Where a line break between two significant tokens on one line goes: after the first, or after the last comment
     * between them, so that the comment stays on the earlier line. -1 when a line already ends between them.
     *
     * @param layout the layout
     * @param previous the earlier token
     * @param token the later token
     *
     * @return the offset of the break, or -1
     */
    static int breakAfter(Layout layout, Token previous, Token token) {
        int at = previous.end();
        for (int k = previous.index() + 1; k < token.index(); k++) {
            Token between = layout.model().tokens().get(k);
            if (
                between.kind() == TokenKind.LINE_TERMINATOR || between.kind().isComment() && between.text().contains(
                    "\n"
                )
            ) {
                return -1;
            }
            if (between.kind().isComment()) {
                at = between.end();
            }
        }
        return at;
    }

    /**
     * Whether a comment lies between two tokens.
     *
     * @param layout the file's layout
     * @param from the token before
     * @param to the token after
     *
     * @return whether one does
     */
    private static boolean hasComment(Layout layout, Token from, Token to) {
        for (int k = from.index() + 1; k < to.index(); k++) {
            if (layout.model().tokens().get(k).kind().isComment()) {
                return true;
            }
        }
        return false;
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
