// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.CaseTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.LabeledStatementTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WhileLoopTree;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The structure that indentation follows: for each significant token, its innermost bracket block, and for a token
 * that starts a line, the container whose content it is and the unit it belongs to. A container is a block, or a
 * pseudo-block, a construct that acts as a block without delimiters: the statements of a {@code case}, a body of
 * {@code if}, {@code else}, {@code for}, {@code while}, or {@code do} that is not a block, the statement of a label,
 * and the type list after {@code implements}, {@code extends}, {@code permits}, or {@code throws}.
 */
final class Structure {

    /**
     * Where a token stands for indentation.
     *
     * @param block
     *     the innermost bracket block holding the token, or {@code null} at the top level
     *
     * @param referenceLine
     *     the line the container's content is indented from: the block's opening line, or the line of the construct a
     *     pseudo-block belongs to
     *
     * @param unitFirst
     *     the first token of the unit the token belongs to: the statement, member, list element, or body; the token
     *     itself when it belongs to no unit
     *
     * @param pseudo
     *     whether the container is a construct without delimiters
     *
     * @param label
     *     whether the container is a labeled statement, whose body is indented like the label
     */
    record Place(Layout.Block block, int referenceLine, Token unitFirst, boolean pseudo, boolean label) {
    }

    private final Layout layout;
    private final Map<Token, Layout.Block> enclosing = new IdentityHashMap<>();
    private final Map<Element, Token> firstTokens = new IdentityHashMap<>();

    /**
     * Records, for each significant token, the innermost block that holds it.
     *
     * @param layout the file's layout
     */
    Structure(Layout layout) {
        this.layout = layout;
        Deque<Layout.Block> open = new ArrayDeque<>();
        for (Token token : layout.significant()) {
            Layout.Block closed = layout.closed(token);
            if (closed != null) {
                enclosing.put(token, closed);
                open.pop();
                continue;
            }
            enclosing.put(token, open.peek());
            Layout.Block opened = layout.opened(token);
            if (opened != null) {
                open.push(opened);
            }
        }
    }

    /**
     * The innermost block holding a token: the block it closes, or the block it lies in.
     *
     * @param token the token
     */
    Layout.Block block(Token token) {
        return enclosing.get(token);
    }

    /**
     * The first significant token of an element.
     *
     * @param element the element
     */
    Token first(Element element) {
        return firstTokens.computeIfAbsent(element, e -> layout.model().firstToken(e.tree()));
    }

    /**
     * Where a token stands: its container and its unit. The walk goes up from the token's owner while the elements
     * stay inside the innermost block's brackets. The first element on the way that is a body of its parent makes that
     * body a pseudo-block; otherwise the block is the container, and the outermost element inside its brackets is the
     * unit. The brackets decide, not the owner of the opening marker, because a quirk can give the brackets to an
     * element that does not contain the block's content, as for the body of an enum constant.
     *
     * @param token the token
     */
    Place place(Token token) {
        Layout.Block block = block(token);
        Element child = null;
        // Invariant: Gap parsing assigns every significant token an owner. An unowned token would need standalone
        // placement.
        assert token.owner() != null : "Placement requires a significant token with an owner";
        for (Element element = token.owner(); inside(element, block); element = element.parent()) {
            Pseudo pseudo = pseudo(element.parent(), element);
            if (pseudo != null) {
                return new Place(block, pseudo.referenceLine, first(element), true, pseudo.label);
            }
            child = element;
        }
        int reference = block == null ? 0 : block.openLine();
        Token unitFirst = child == null ? token : first(child);
        return new Place(block, reference, unitFirst, false, false);
    }

    /**
     * Whether an element lies inside a block's brackets; at the top level, every element but the file does.
     *
     * @param element the element
     * @param block the block
     */
    static boolean inside(Element element, Layout.Block block) {
        if (block == null) {
            return element.parent() != null;
        }
        return element.start() > block.open().start() && element.end() <= block.close().start();
    }

    /**
     * A pseudo-block that a token belongs to.
     *
     * @param referenceLine the line its content is indented from
     * @param label whether it is a labeled statement
     */
    private record Pseudo(int referenceLine, boolean label) {
    }

    /**
     * The pseudo-block an element is the content of, as a body of its parent, or {@code null}.
     *
     * @param parent the element
     * @param element the element
     */
    private Pseudo pseudo(Element parent, Element element) {
        // Invariant: The containment test excludes the root. Without a parent there would be no enclosing pseudo-block
        // to infer.
        assert parent != null : "A contained element has a parent";
        if (element.kind() == Tree.Kind.BLOCK) {
            return null;
        }
        Tree tree = parent.tree();
        Tree body = element.tree();
        int line = layout.lineOf(first(parent)).number();
        if (tree instanceof IfTree) {
            IfTree statement = (IfTree) tree;
            if (statement.getThenStatement() == body) {
                return new Pseudo(line, false);
            }
            if (statement.getElseStatement() == body && !(body instanceof IfTree)) {
                return new Pseudo(layout.lineOf(layout.previous(first(element))).number(), false);
            }
            return null;
        }
        if (
            tree instanceof WhileLoopTree && ((WhileLoopTree) tree).getStatement() == body
            || tree instanceof ForLoopTree && ((ForLoopTree) tree).getStatement() == body
            || tree instanceof EnhancedForLoopTree && ((EnhancedForLoopTree) tree).getStatement() == body
            || tree instanceof DoWhileLoopTree && ((DoWhileLoopTree) tree).getStatement() == body
        ) {
            return new Pseudo(line, false);
        }
        List<? extends Tree> types = typeList(tree, body);
        if (types != null) {
            Token keyword = layout.previous(layout.model().firstToken(types.get(0)));
            return new Pseudo(layout.lineOf(keyword).number(), false);
        }
        if (tree instanceof LabeledStatementTree label) {
            // Defensive decision: Keep a different child outside the pseudo-block if the label grammar changes.
            if (label.getStatement() != body) {
                // Unreachable defensive path: The labeled statement grammar has only one child, its body.
                return null;
            }
            return new Pseudo(line, true);
        }
        if (tree instanceof CaseTree) {
            CaseTree kase = (CaseTree) tree;
            List<? extends Tree> statements = kase.getStatements();
            if (statements != null && statements.contains(body) || kase.getBody() == body) {
                return new Pseudo(line, false);
            }
        }
        return null;
    }

    /**
     * The list of types after {@code implements}, {@code extends}, {@code permits}, or {@code throws} that holds a type
     * of a declaration, or {@code null}. Such a list acts as a block whose delimiters take no space: its items are
     * indented one unit from the line of its keyword.
     *
     * @param tree the tree
     * @param type the type that may stand in the declaration's list
     */
    private static List<? extends Tree> typeList(Tree tree, Tree type) {
        if (tree instanceof ClassTree declaration) {
            if (declaration.getImplementsClause().contains(type)) {
                return declaration.getImplementsClause();
            }
            if (declaration.getExtendsClause() == type) {
                return List.of(type);
            }
            List<? extends Tree> permits = declaration.getPermitsClause();
            // Defensive decision: An alternate compiler may represent an absent permits clause as null.
            if (permits == null) {
                // Unreachable defensive path: javac always supplies a list, empty when the clause is absent.
                return null;
            }
            if (permits.contains(type)) {
                return permits;
            }
        }
        if (tree instanceof MethodTree method && method.getThrows().contains(type)) {
            return method.getThrows();
        }
        return null;
    }
}
