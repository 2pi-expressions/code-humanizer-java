// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static com.twopiexpressions.humanizer.java.engine.rules.Pair.is;
import static com.twopiexpressions.humanizer.java.engine.rules.Pair.kind;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.CompoundAssignmentTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.Tree;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The whitespace rules of slice E1: spaces between two tokens on one line. They never add or remove a line
 * break, and never look inside comments or literals.
 */
public final class Whitespace {

    /**
     * The identifier of the rule for missing spaces.
     */
    public static final String REQUIRED = "whitespace-required";

    /**
     * The identifier of the rule for forbidden spaces.
     */
    public static final String FORBIDDEN = "whitespace-forbidden";

    /**
     * The identifier of the rule for spaces that end a line that is not blank; blank lines have their own rule.
     */
    public static final String TRAILING = "trailing-whitespace";

    /**
     * A space precedes the {@code //} of a comment that follows code, and one follows every {@code //}.
     */
    public static final String LINE_COMMENT = "line-comment-space";

    /**
     * The owners of braces that open a body: a space goes before such a brace.
     */
    private static final Set<Tree.Kind> BODIES = EnumSet.of(
        Tree.Kind.BLOCK,
        Tree.Kind.CLASS,
        Tree.Kind.INTERFACE,
        Tree.Kind.ENUM,
        Tree.Kind.RECORD,
        Tree.Kind.ANNOTATION_TYPE,
        Tree.Kind.SWITCH,
        Tree.Kind.SWITCH_EXPRESSION,
        Tree.Kind.MODULE
    );

    /**
     * The prefix unary operators, which touch their operand.
     */
    private static final Set<Tree.Kind> PREFIX = EnumSet.of(
        Tree.Kind.PREFIX_INCREMENT,
        Tree.Kind.PREFIX_DECREMENT,
        Tree.Kind.UNARY_PLUS,
        Tree.Kind.UNARY_MINUS,
        Tree.Kind.BITWISE_COMPLEMENT,
        Tree.Kind.LOGICAL_COMPLEMENT
    );

    /**
     * The postfix unary operators, which touch their operand.
     */
    private static final Set<Tree.Kind> POSTFIX = EnumSet.of(Tree.Kind.POSTFIX_INCREMENT, Tree.Kind.POSTFIX_DECREMENT);

    /**
     * The kinds whose name or type touches the parenthesis that follows it.
     */
    private static final Set<Tree.Kind> CALLS = EnumSet.of(
        Tree.Kind.METHOD,
        Tree.Kind.METHOD_INVOCATION,
        Tree.Kind.NEW_CLASS,
        Tree.Kind.ANNOTATION,
        Tree.Kind.TYPE_ANNOTATION
    );

    /**
     * The tokens that may follow a body's closing brace without a space between.
     */
    private static final Set<String> AFTER_BODY = Set.of(")", ";", ",", ".", "]");

    /**
     * Not instantiable: static members only.
     */
    private Whitespace() {
        // Static members only.
    }

    /**
     * The three rules, in order.
     *
     * @return the rules
     */
    public static List<Rule> rules() {
        return List.of(
            rule(REQUIRED, Whitespace::required),
            rule(FORBIDDEN, Whitespace::forbidden),
            rule(TRAILING, Whitespace::trailing),
            rule(LINE_COMMENT, Whitespace::lineComments)
        );
    }

    /**
     * Normalizes optional horizontal alignment around operators during explicit reformatting.
     */
    public static Rule formattingRule() {
        return rule(
            REQUIRED,
            layout -> {
                List<Violation> violations = new ArrayList<>();
                for (Pair pair : Pair.all(layout)) {
                    int start = pair.left().end();
                    int end = pair.right().start();
                    if (
                        pair.judged() && pair.space() && !layout.text().substring(start, end).equals(" ")
                        && (isSpacedOperator(pair.left()) || isSpacedOperator(pair.right()))
                    ) {
                        violations.add(Violation.repairable(
                            layout,
                            REQUIRED,
                            start,
                            end,
                            "Use one space around the operator",
                            List.of(new Edit(start, end, " "))
                        ));
                    }
                }
                return violations;
            }
        );
    }

    /**
     * A space separates two tokens where Java's style guides agree that one goes, and where the configuration requires
     * one.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> required(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Pair pair : Pair.all(layout)) {
            if (!pair.judged() || !pair.touching()) {
                continue;
            }
            String why = requiredBetween(pair.left(), pair.right());
            if (why == null) {
                why = configured(layout, pair.left(), pair.right(), Configuration.Spacing.REQUIRED);
            }
            if (why != null) {
                int at = pair.left().end();
                violations.add(
                    Violation.repairable(layout, REQUIRED, at, at, "A space must " + why, List.of(Edit.insert(at, " ")))
                );
            }
        }
        return violations;
    }

    /**
     * Why a space must separate two touching tokens, or {@code null} when none must.
     *
     * @param left the token on the left
     * @param right the token on the right
     */
    private static String requiredBetween(Token left, Token right) {
        if (sameBraces(left, right)) {
            return null;
        }
        if (is(left, ",") && right.role() != Role.CLOSE && !is(right, ";")) {
            return "follow a comma";
        }
        if (is(left, ";") && right.role() != Role.CLOSE && !is(right, ";")) {
            return "follow a semicolon";
        }
        if (isSpacedOperator(left)) {
            return "follow '" + left.value() + "'";
        }
        if (isSpacedOperator(right)) {
            return "precede '" + right.value() + "'";
        }
        if (left.role() == Role.KEYWORD && (is(right, "(") || is(right, "{"))) {
            return "follow '" + left.value() + "'";
        }
        if (isBodyOpen(right)) {
            return "precede the '{' that opens a body";
        }
        if (isBodyClose(left) && !AFTER_BODY.contains(right.value())) {
            return "follow the '}' that closes a body";
        }
        if (is(left, "...")) {
            return "follow the '...' of a variable-arity parameter";
        }
        return null;
    }

    /**
     * Why a configurable space must be written, or must not be, between two tokens on one line, or {@code null} when
     * the configuration accepts what is there. The places are just inside a pair of brackets of a configured kind, and
     * after the closing parenthesis of a cast.
     *
     * @param layout the file's layout
     * @param left the token on the left
     * @param right the token on the right
     * @param wanted the spacing the configuration wants at this place
     */
    private static String configured(Layout layout, Token left, Token right, Configuration.Spacing wanted) {
        Configuration.Spaces spaces = layout.config().spaces();
        if (sameBraces(left, right)) {
            return null;
        }
        Layout.Block opened = layout.opened(left);
        if (opened != null && opened.close() != right) {
            Place place = place(left);
            if (place != null && place.spacing(spaces) == wanted) {
                return "follow the '" + left.value() + "' " + place.description;
            }
        }
        Layout.Block closed = layout.closed(right);
        if (closed != null && closed.open() != left) {
            Place place = place(closed.open());
            if (place != null && place.spacing(spaces) == wanted) {
                return "precede the '" + right.value() + "' " + place.description;
            }
        }
        if (is(left, ")") && kind(left) == Tree.Kind.TYPE_CAST && spaces.afterCast() == wanted) {
            return "follow the ')' of a cast";
        }
        return null;
    }

    /**
     * A configurable place just inside brackets: the kind of brackets, and the words that name it in messages.
     */
    private enum Place {
        /**
         * The braces of an array initializer.
         */
        INITIALIZER("of an array initializer"),

        /**
         * Parentheses that hold expressions.
         */
        EXPRESSION("of parentheses that hold expressions"),

        /**
         * Parentheses that hold declarations.
         */
        DECLARATION("of parentheses that hold declarations"),

        /**
         * The parentheses of an annotation's arguments.
         */
        ANNOTATION("of an annotation's arguments"),

        /**
         * The parentheses of a cast.
         */
        CAST("of a cast"),

        /**
         * The angle brackets of type arguments or type parameters.
         */
        ANGLE("of type arguments or parameters"),

        /**
         * The brackets of an index or a dimension.
         */
        INDEX("of an index or a dimension"),

        /**
         * The braces of a body written on one line.
         */
        BLOCK("of a body written on one line");

        private final String description;

        /**
         * Creates a place.
         *
         * @param description how findings name it
         */
        Place(String description) {
            this.description = description;
        }

        /**
         * The spacing the configuration sets for this place.
         *
         * @param spaces the configured spaces
         *
         * @return the spacing
         */
        Configuration.Spacing spacing(Configuration.Spaces spaces) {
            return switch (this) {
                case INITIALIZER -> spaces.initializerBraces();
                case EXPRESSION -> spaces.expressionParentheses();
                case DECLARATION -> spaces.declarationParentheses();
                case ANNOTATION -> spaces.annotationParentheses();
                case CAST -> spaces.castParentheses();
                case ANGLE -> spaces.angleBrackets();
                case INDEX -> spaces.indexBrackets();
                case BLOCK -> spaces.blockBraces();
            };
        }
    }

    /**
     * The configurable place an opening bracket begins, or {@code null}.
     *
     * @param open the opening bracket
     */
    private static Place place(Token open) {
        Tree.Kind kind = kind(open);
        if (is(open, "{")) {
            if (kind == Tree.Kind.NEW_ARRAY) {
                return Place.INITIALIZER;
            }
            // Defensive decision: Unknown brace owners must not inherit block spacing.
            if (!BODIES.contains(kind)) {
                // Unreachable defensive path: The brace grammar and enum quirk supply only these owners.
                return null;
            }
            return Place.BLOCK;
        }
        if (is(open, "<")) {
            return Place.ANGLE;
        }
        if (is(open, "[")) {
            // Defensive decision: Leave an unrecognized bracket pair unconfigured.
            if (kind != Tree.Kind.ARRAY_ACCESS && kind != Tree.Kind.NEW_ARRAY) {
                // Unreachable defensive path: The grammar admits contents only in an index or allocation dimension.
                return null;
            }
            return Place.INDEX;
        }
        return switch (kind) {
            case METHOD_INVOCATION, NEW_CLASS, PARENTHESIZED, FOR_LOOP, ENHANCED_FOR_LOOP -> Place.EXPRESSION;
            case METHOD, LAMBDA_EXPRESSION, CATCH, TRY, RECORD -> Place.DECLARATION;
            case ANNOTATION, TYPE_ANNOTATION -> Place.ANNOTATION;
            case TYPE_CAST -> Place.CAST;
            default -> null;
        };
    }

    /**
     * No space separates two tokens where Java's style guides agree that none goes, and where the configuration forbids
     * one.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> forbidden(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        for (Pair pair : Pair.all(layout)) {
            if (!pair.judged() || !pair.space()) {
                continue;
            }
            String why = forbiddenBetween(pair.left(), pair.right());
            if (why == null) {
                why = configured(layout, pair.left(), pair.right(), Configuration.Spacing.FORBIDDEN);
            }
            if (why != null) {
                int start = pair.left().end();
                int end = pair.right().start();
                violations.add(
                    Violation.repairable(
                        layout, FORBIDDEN, start, end, "No space may " + why, List.of(new Edit(start, end, ""))
                    )
                );
            }
        }
        return violations;
    }

    /**
     * Whether two tokens are braces of the same kind, as in <code>{{</code> or <code>}}}</code>. No space separates
     * them, whatever the braces belong to: a double-brace initializer, nested array initializers, or bodies that close
     * together on one line.
     *
     * @param left the token on the left
     * @param right the token on the right
     */
    private static boolean sameBraces(Token left, Token right) {
        return (is(left, "{") || is(left, "}")) && left.value().equals(right.value());
    }

    /**
     * Why no space may separate two tokens on one line, or {@code null} when one may.
     *
     * @param left the token on the left
     * @param right the token on the right
     */
    private static String forbiddenBetween(Token left, Token right) {
        if (sameBraces(left, right)) {
            return "separate two braces of the same kind";
        }
        if (is(right, ",")) {
            return "precede a comma";
        }
        if (
            is(right, ";") && kind(
                right
            ) != Tree.Kind.EMPTY_STATEMENT && left.role() != Role.OPEN && !is(
                left, ";"
            )
        ) {
            return "precede a semicolon";
        }
        if (isPrefixOperator(left)) {
            return "follow the prefix operator '" + left.value() + "'";
        }
        if (left.role() != Role.OPERATOR && POSTFIX.contains(kind(right))) {
            // Invariant: The postfix grammar gives the operand its own span and owns only the operator.
            // Other tokens would need the ordinary spacing checks below.
            assert right.role() == Role.OPERATOR : "The postfix expression directly owns only its operator";
            return "precede the postfix operator '" + right.value() + "'";
        }
        if (isDot(left)) {
            return "follow '" + left.value() + "'";
        }
        if (isDot(right)) {
            return "precede '" + right.value() + "'";
        }
        if (is(right, "(") && CALLS.contains(kind(right))) {
            return "precede the '(' of arguments or parameters";
        }
        if (is(right, "[") && !inAnnotation(left)) {
            return "precede '['";
        }
        if (is(left, "@")) {
            return "follow '@'";
        }
        if (is(right, "...") && !inAnnotation(left)) {
            return "precede the '...' of a variable-arity parameter";
        }
        if (is(right, ":") && (kind(right) == Tree.Kind.LABELED_STATEMENT || kind(right) == Tree.Kind.CASE)) {
            return "precede the ':' of a label or case";
        }
        return null;
    }

    /**
     * No spaces or tabs end a line that holds anything else, outside comments and text blocks.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> trailing(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        String text = layout.text();
        for (Layout.Line line : layout.lines()) {
            int end = line.contentEnd();
            if (
                end == line.start() || text.charAt(end - 1) != ' ' && text.charAt(end - 1) != '\t' || line.isBlank(text)
            ) {
                continue;
            }
            Token token = layout.model().tokenAt(end - 1);
            if (token.kind() != TokenKind.WHITESPACE) {
                continue;
            }
            violations.add(Violation.repairable(
                layout,
                TRAILING,
                token.start(),
                end,
                "No spaces or tabs may end a line",
                List.of(new Edit(token.start(), end, ""))
            ));
        }
        return violations;
    }

    /**
     * A space separates the {@code //} that begins a comment from code before it on its line, and from the comment's
     * text after it. A comment with no text and markers that tools read without a space are left as written:
     * Eclipse's {@code //$NON-NLS-1$} and IntelliJ IDEA's {@code //noinspection}. The lexer assigns a different
     * token kind to a run of at least three slashes.
     *
     * @param layout the file's layout
     */
    private static List<Violation> lineComments(Layout layout) {
        List<Violation> violations = new ArrayList<>();
        String text = layout.text();
        for (Token token : layout.model().tokens()) {
            if (token.kind() != TokenKind.LINE_COMMENT) {
                continue;
            }
            int at = token.start();
            if (at > 0) {
                char before = text.charAt(at - 1);
                Token previous = layout.model().previousSignificant(token);
                if (before != ' ' && before != '\t' && before != '\n' && before != '\r' && previous != null) {
                    violations.add(Violation.repairable(
                        layout,
                        LINE_COMMENT,
                        at,
                        at + 2,
                        "A space precedes the '//' of a comment that follows code",
                        List.of(Edit.insert(at, " "))
                    ));
                }
            }
            String rest = text.substring(at + 2, token.end());
            if (
                !rest.isEmpty() && !Character.isWhitespace(rest.charAt(0))
                && !rest.startsWith("$") && !rest.startsWith("noinspection")
            ) {
                violations.add(Violation.repairable(
                    layout,
                    LINE_COMMENT,
                    at,
                    at + 2,
                    "A space follows the '//' that begins a comment",
                    List.of(new Edit(at, token.end(), "// " + rest))
                ));
            }
        }
        return violations;
    }

    /**
     * Operators with a space on both sides: binary, assignment, conditional, and the like.
     *
     * @param token the token
     */
    private static boolean isSpacedOperator(Token token) {
        Tree.Kind kind = kind(token);
        Tree tree = token.owner().tree();
        if (token.role() == Role.OPERATOR) {
            if (tree instanceof LiteralTree) {
                return false;
            }
            return (
                tree instanceof BinaryTree || tree instanceof AssignmentTree || tree instanceof CompoundAssignmentTree
                || kind == Tree.Kind.CONDITIONAL_EXPRESSION || kind == Tree.Kind.VARIABLE
            );
        }
        if (token.role() == Role.PUNCTUATION) {
            return (
                is(token, "->")
                || is(token, ":") && (kind == Tree.Kind.ENHANCED_FOR_LOOP || kind == Tree.Kind.ASSERT)
                || is(token, "&") || is(token, "|")
            );
        }
        return false;
    }

    /**
     * Whether a token belongs to an annotation, after which a space before '[' is usual, as in {@code String @A []}.
     *
     * @param token the token
     */
    private static boolean inAnnotation(Token token) {
        var owner = token.owner();
        while (owner.kind() == Tree.Kind.IDENTIFIER || owner.kind() == Tree.Kind.MEMBER_SELECT) {
            owner = owner.parent();
        }
        // Defensive decision: Preserve the space if an alternate parser uses a declaration annotation here.
        if (owner.kind() == Tree.Kind.ANNOTATION) {
            // Unreachable defensive path: javac assigns TYPE_ANNOTATION to dimension and varargs annotations.
            return true;
        }
        return owner.kind() == Tree.Kind.TYPE_ANNOTATION;
    }

    /**
     * Whether a token is a prefix operator. javac folds a minus before a decimal literal into the literal, so the space
     * after such a minus is part of the literal's text, and removing it would change the literal as javac reads it.
     *
     * @param token the token
     */
    private static boolean isPrefixOperator(Token token) {
        return token.role() == Role.OPERATOR && PREFIX.contains(kind(token));
    }

    /**
     * Whether a token is a member-access dot.
     *
     * @param token a token
     *
     * @return whether it is
     */
    private static boolean isDot(Token token) {
        return is(token, ".") || is(token, "::");
    }

    /**
     * Whether a token opens a body.
     *
     * @param token a token
     *
     * @return whether it does
     */
    private static boolean isBodyOpen(Token token) {
        return is(token, "{") && BODIES.contains(kind(token));
    }

    /**
     * Whether a token closes a body.
     *
     * @param token a token
     *
     * @return whether it does
     */
    private static boolean isBodyClose(Token token) {
        return is(token, "}") && BODIES.contains(kind(token));
    }

    /**
     * A rule from its identifier and its check.
     *
     * @param id the rule's identifier
     * @param check what the rule reports in a file
     *
     * @return the rule
     */
    private static Rule rule(String id, java.util.function.Function<Layout, List<Violation>> check) {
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
