// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.InstanceOfTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.List;

/**
 * Line breaks at operators (guideline 23): a binary operator, {@code instanceof}, or the {@code ?} or {@code :} of a
 * conditional expression at a line break begins the line after the break, never ends the line before it. The line then
 * shows at its start that it continues an expression, and an operand added at the end adds lines without changing the
 * last one. An assignment's operator is not among them: a line may end with {@code =}, as before an array initializer.
 */
public final class Operators {

    /**
     * An operator at a line break begins the line after it.
     */
    public static final String LINE = "operator-line";

    /**
     * Not instantiable: static members only.
     */
    private Operators() {
        // Static members only.
    }

    /**
     * The rules.
     *
     * @return the rules of this slice
     */
    public static List<Rule> rules() {
        return List.of(new Rule() {
            @Override
            public String id() {
                return LINE;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return violations(layout);
            }
        });
    }

    /**
     * Each operator that ends its line moves to the start of the line of its right operand. One that stands on a line
     * of its own, ending it, has its right operand joined to its line instead.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    static List<Violation> violations(Layout layout) {
        SourceModel model = layout.model();
        List<Violation> violations = new ArrayList<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitBinary(BinaryTree tree, Void unused) {
                check(layout, tree.getLeftOperand(), tree.getRightOperand(), violations);
                return super.visitBinary(tree, unused);
            }

            @Override
            public Void visitInstanceOf(InstanceOfTree tree, Void unused) {
                Tree right = tree.getPattern() != null ? tree.getPattern() : tree.getType();
                check(layout, tree.getExpression(), right, violations);
                return super.visitInstanceOf(tree, unused);
            }

            @Override
            public Void visitConditionalExpression(ConditionalExpressionTree tree, Void unused) {
                check(layout, tree.getCondition(), tree.getTrueExpression(), violations);
                check(layout, tree.getTrueExpression(), tree.getFalseExpression(), violations);
                return super.visitConditionalExpression(tree, unused);
            }
        }.scan(model.unit(), null);
        violations.sort((a, b) -> Integer.compare(a.finding().start(), b.finding().start()));
        return violations;
    }

    /**
     * Checks the operator between two operands: the significant tokens after the left operand and before the right one.
     *
     * @param layout the file's layout
     * @param left the left operand
     * @param right the right operand
     * @param violations the violations to add to
     */
    private static void check(Layout layout, Tree left, Tree right, List<Violation> violations) {
        // The expression grammar places an operator between its written operands.
        Token leftLast = layout.model().lastToken(left);
        Token rightFirst = layout.model().firstToken(right);
        Token first = layout.next(leftLast);
        Token last = layout.previous(rightFirst);
        if (!lineBreak(layout, last, rightFirst)) {
            return;
        }
        if (StringLiteralReflow.alignedJoin(layout, leftLast, last, rightFirst)) {
            return;
        }
        String operator = layout.text().substring(first.start(), last.end());
        String message = "'" + operator + "' at a line break begins the line after it";
        List<Edit> edits;
        if (lineBreak(layout, leftLast, first)) {
            edits = comment(layout, last, rightFirst) ? null : List.of(new Edit(last.end(), rightFirst.start(), " "));
        } else {
            int from = leftLast.end();
            for (int k = leftLast.index() + 1; k < first.index(); k++) {
                Token between = layout.model().tokens().get(k);
                if (between.kind().isComment()) {
                    from = between.end();
                }
            }
            edits = List.of(new Edit(from, last.end(), ""), Edit.insert(rightFirst.start(), operator + " "));
        }
        violations.add(
            edits == null
            ? Violation.unrepairable(layout, LINE, first.start(), last.end(), message)
            : Violation.repairable(layout, LINE, first.start(), last.end(), message, edits)
        );
    }

    /**
     * Whether a line ends between two tokens.
     *
     * @param layout the file's layout
     * @param from the earlier token
     * @param to the later token
     */
    private static boolean lineBreak(Layout layout, Token from, Token to) {
        for (int k = from.index() + 1; k < to.index(); k++) {
            Token token = layout.model().tokens().get(k);
            if (
                token.kind() == TokenKind.LINE_TERMINATOR
                || token.kind().isComment() && (token.text().indexOf('\n') >= 0 || token.text().indexOf('\r') >= 0)
            ) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a comment lies between two tokens.
     *
     * @param layout the file's layout
     * @param from the earlier token
     * @param to the later token
     */
    private static boolean comment(Layout layout, Token from, Token to) {
        for (int k = from.index() + 1; k < to.index(); k++) {
            if (layout.model().tokens().get(k).kind().isComment()) {
                return true;
            }
        }
        return false;
    }
}
