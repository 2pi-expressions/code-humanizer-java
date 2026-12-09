// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.CompoundAssignmentTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePathScanner;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Parentheses around an expression that continues on lines of its own, unless the configuration turns them off: the
 * expression of a {@code return}, and the value of an assignment, a variable's initializer or the right side of an
 * assignment statement. {@code return (} or {@code = (} ends the statement's first line, the expression's lines follow
 * one unit deeper, and {@code );} begins its last line. The expression then reads as the content of a block, like the
 * condition of an {@code if} between its parentheses, rather than as continuation lines, in any continuation style.
 * The parentheses group the whole expression, so they cannot change how it is evaluated. {@link LongLines} introduces
 * the same parentheses when splitting a long statement at an outer operator or when opening existing blocks cannot
 * make the statement fit.
 */
public final class Parentheses {

    /**
     * A return expression that continues on lines of its own is wrapped in parentheses, unless the configuration turns
     * them off.
     */
    public static final String RETURN = "return-parentheses";

    /**
     * An assigned value that continues on lines of its own is wrapped in parentheses, unless the configuration turns
     * them off.
     */
    public static final String ASSIGNMENT = "assignment-parentheses";

    /**
     * The elements whose variables are statements or members, whose initializers parentheses can wrap; not those of a
     * {@code for} header, a {@code try} resource, or a lambda's parameters.
     */
    private static final Set<Tree.Kind> DECLARING = EnumSet.of(
        Tree.Kind.BLOCK,
        Tree.Kind.CASE,
        Tree.Kind.CLASS,
        Tree.Kind.INTERFACE,
        Tree.Kind.ENUM,
        Tree.Kind.RECORD,
        Tree.Kind.ANNOTATION_TYPE
    );

    /**
     * Not instantiable: static members only.
     */
    private Parentheses() {
        // Static members only.
    }

    /**
     * The rules: return parentheses, then assignment parentheses.
     *
     * @return the rules of this slice
     */
    public static List<Rule> rules() {
        return List.of(rule(RETURN), rule(ASSIGNMENT));
    }

    /**
     * The rule for the sites of one kind.
     *
     * @param id the rule's identifier, which is the kind
     */
    private static Rule rule(String id) {
        return new Rule() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return violations(layout, id);
            }
        };
    }

    /**
     * A statement whose expression parentheses can wrap: one not in parentheses already.
     *
     * @param rule the rule that wraps it: {@link #RETURN} or {@link #ASSIGNMENT}
     * @param unitFirst the statement's or declaration's first token
     * @param anchor the token the opening parenthesis follows: {@code return}, or the assignment's operator
     * @param first the expression's first token
     * @param last the expression's last token
     * @param terminator the semicolon that ends the statement
     */
    record Site(String rule, Token unitFirst, Token anchor, Token first, Token last, Token terminator) {
    }

    /**
     * The statements of a file whose expression parentheses can wrap, of the kinds the configuration turns on.
     *
     * @param layout the file's layout
     *
     * @return the statements
     */
    static List<Site> sites(Layout layout) {
        SiteScanner scanner = new SiteScanner(layout);
        if (scanner.returns || scanner.assignments) {
            scanner.scan(layout.model().unit(), null);
        }
        return scanner.sites;
    }

    /**
     * Collects the sites of one file: returned values, initializers of declared variables, and assigned values.
     */
    private static final class SiteScanner extends TreePathScanner<Void, Void> {

        /**
         * The file's layout.
         */
        private final Layout layout;

        /**
         * The file's source model.
         */
        private final SourceModel model;

        /**
         * Whether returned values are wrapped.
         */
        private final boolean returns;

        /**
         * Whether assigned and initializing values are wrapped.
         */
        private final boolean assignments;

        /**
         * The sites found so far, in source order.
         */
        private final List<Site> sites = new ArrayList<>();

        /**
         * Prepares a scan of one file, with the kinds of site its configuration turns on.
         *
         * @param layout the file's layout
         */
        SiteScanner(Layout layout) {
            this.layout = layout;
            this.model = layout.model();
            this.returns = layout.config().returnParentheses();
            this.assignments = layout.config().assignmentParentheses();
        }

        @Override
        public Void visitReturn(ReturnTree statement, Void unused) {
            if (returns) {
                // Defensive decision: An unpositioned return cannot anchor a wrapping edit.
                if (model.element(statement) == null) {
                    // Unreachable defensive path: The grammar cannot consume a written return without its span.
                    return super.visitReturn(statement, unused);
                }
                add(RETURN, statement, model.firstToken(statement), statement.getExpression());
            }
            return super.visitReturn(statement, unused);
        }

        @Override
        public Void visitVariable(VariableTree variable, Void unused) {
            Tree parent = getCurrentPath().getParentPath().getLeaf();
            ExpressionTree value = variable.getInitializer();
            if (assignments && value != null && model.element(value) != null) {
                // Defensive decision: A variable without a positioned declaration cannot anchor a wrap.
                if (model.element(variable) == null) {
                    // Unreachable defensive path: javac positions initialized variables, including enum constants.
                    return super.visitVariable(variable, unused);
                }
                if (DECLARING.contains(parent.getKind()) && !(
                    value instanceof NewArrayTree array && array.getType() == null
                )) {
                    Token first = model.firstToken(variable);
                    Token before = layout.previous(first);
                    if (before == null || !before.value().equals(",")) {
                        add(ASSIGNMENT, variable, layout.previous(model.firstToken(value)), value);
                    }
                }
            }
            return super.visitVariable(variable, unused);
        }

        @Override
        public Void visitExpressionStatement(ExpressionStatementTree statement, Void unused) {
            ExpressionTree expression = statement.getExpression();
            ExpressionTree value = (
                expression instanceof AssignmentTree assignment ? assignment.getExpression()
                : expression instanceof CompoundAssignmentTree compound ? compound.getExpression() : null
            );
            if (assignments && value != null) {
                // Defensive decision: A missing assignment or operand span rules out a safe edit.
                if (model.element(value) == null || model.element(statement) == null) {
                    // Unreachable defensive path: The expression-statement grammar consumes both written spans.
                    return super.visitExpressionStatement(statement, unused);
                }
                add(ASSIGNMENT, statement, layout.previous(model.firstToken(value)), value);
            }
            return super.visitExpressionStatement(statement, unused);
        }

        /**
         * Adds a site when its expression is not in parentheses already, its anchor is {@code return} or an
         * assignment's operator, and a semicolon ends the statement right after the expression.
         *
         * @param rule the wrapping rule for the site
         * @param statement the statement that contains the expression
         * @param anchor the return keyword or assignment operator
         * @param expression the expression to wrap, when present
         */
        private void add(String rule, Tree statement, Token anchor, ExpressionTree expression) {
            if (expression == null || expression.getKind() == Tree.Kind.PARENTHESIZED) {
                return;
            }
            // Defensive decision: Decline incomplete expression sites if the caller supplies one.
            if (anchor == null || model.element(expression) == null) {
                // Unreachable defensive path: Every caller supplies a written anchor and a positionable value.
                return;
            }
            Token unitFirst = model.firstToken(statement);
            Token first = model.firstToken(expression);
            Token last = model.lastToken(expression);
            Token terminator = layout.next(last);
            boolean anchored = rule.equals(RETURN) ? anchor.value().equals("return") : anchor.value().endsWith("=");
            // Defensive decision: A missing boundary precludes a wrapping site.
            if (terminator == null) {
                // Unreachable defensive path: Written values have a separator, closer, or statement terminator.
                return;
            }
            if (terminator.value().equals(";") && anchored) {
                sites.add(new Site(rule, unitFirst, anchor, first, last, terminator));
            }
        }
    }

    /**
     * Each expression of a kind that spans lines through lines of its own, not only through the blocks inside it, is
     * wrapped in parentheses. A call whose arguments span lines, or a lambda whose body does, holds its lines in its
     * own block already, and is left alone.
     *
     * @param layout the file's layout
     * @param rule the kind: {@link #RETURN} or {@link #ASSIGNMENT}
     *
     * @return the violations
     */
    static List<Violation> violations(Layout layout, String rule) {
        List<Violation> violations = new ArrayList<>();
        Structure structure = null;
        for (Site site : sites(layout)) {
            if (!site.rule().equals(rule) || layout.lineOf(site.anchor()) == layout.lineOf(site.last())) {
                continue;
            }
            structure = structure == null ? new Structure(layout) : structure;
            if (!continues(layout, structure, site)) {
                continue;
            }
            String message = (
                (rule.equals(RETURN) ? "A return expression" : "An assigned value")
                + " that spans lines is wrapped in parentheses: '" + site.anchor().value() + " (' ends its first line, "
                + "and ');' begins its last"
            );
            List<Edit> edits = edits(layout, site);
            violations.add(
                edits == null
                ? Violation.unrepairable(layout, rule, site.anchor().start(), site.terminator().end(), message)
                : Violation.repairable(layout, rule, site.anchor().start(), site.terminator().end(), message, edits)
            );
        }
        return violations;
    }

    /**
     * Whether an expression continues on a line of its own: a line that begins with a token of the expression outside
     * the blocks inside it, other than an opening brace.
     *
     * @param layout the file's layout
     * @param structure the structure of the file's blocks
     * @param site the statement
     */
    private static boolean continues(Layout layout, Structure structure, Site site) {
        int to = layout.lineOf(site.last()).number();
        for (int n = layout.lineOf(site.anchor()).number() + 1; n <= to; n++) {
            Layout.Line line = layout.line(n);
            if (!line.hasCode() || line.insideToken()) {
                continue;
            }
            Token first = line.first();
            if (first.role() == Role.OPEN && first.value().equals("{")) {
                continue;
            }
            if (structure.place(first).unitFirst() == site.unitFirst()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The edits that wrap an expression in parentheses: {@code (} and a line break after the anchor, and a line break
     * and {@code )} before the semicolon, at the indentation of the anchor's line. The lines between keep their
     * indentation for the block layout rules to settle. Comments after the anchor stay after {@code (} when the
     * expression begins a later line, as in {@code return ( // why}. {@code null} when a comment lies in the way: one
     * on the expression's first line before it, or one between the expression and the semicolon.
     *
     * @param layout the file's layout
     * @param site the statement
     *
     * @return the edits, or {@code null}
     */
    static List<Edit> edits(Layout layout, Site site) {
        if (commentBetween(layout, site.last(), site.terminator())) {
            return null;
        }
        Layout.Line line = layout.lineOf(site.anchor());
        String terminator = layout.model().lineTerminatorAt(line.start());
        String inner = layout.indentation(layout.width(line.indentation()) + layout.config().unitWidth());
        Edit open;
        if (!commentBetween(layout, site.anchor(), site.first())) {
            open = new Edit(site.anchor().end(), site.first().start(), " (" + terminator + inner);
        } else if (breaksAfterComments(layout, site.anchor(), site.first())) {
            open = Edit.insert(site.anchor().end(), " (");
        } else {
            return null;
        }
        return List.of(
            open, new Edit(site.last().end(), site.terminator().start(), terminator + line.indentation() + ")")
        );
    }

    /**
     * Whether a line ends after the last comment between two tokens, so that the later token begins a line of its own.
     *
     * @param layout the file's layout
     * @param from the token before
     * @param to the token after
     */
    private static boolean breaksAfterComments(Layout layout, Token from, Token to) {
        boolean breaks = false;
        for (int k = from.index() + 1; k < to.index(); k++) {
            Token token = layout.model().tokens().get(k);
            if (token.kind().isComment()) {
                breaks = false;
            } else if (token.kind() == TokenKind.LINE_TERMINATOR) {
                breaks = true;
            }
        }
        return breaks;
    }

    /**
     * Whether a comment lies between two tokens.
     *
     * @param layout the file's layout
     * @param from the token before
     * @param to the token after
     */
    private static boolean commentBetween(Layout layout, Token from, Token to) {
        for (int k = from.index() + 1; k < to.index(); k++) {
            if (layout.model().tokens().get(k).kind().isComment()) {
                return true;
            }
        }
        return false;
    }
}
