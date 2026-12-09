// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.EmptyStatementTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.InstanceOfTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.FileStatistics;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Element;
import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Guideline 5 chooses breaks at structural boundaries. Enclosing blocks open before their contents. Within an
 * expression, the lowest-precedence operator takes priority over blocks inside its operands. Where enabled,
 * {@link Parentheses} encloses a returned or assigned expression split at an operator. Blocks otherwise open from
 * right to left, keeping their content together if it fits and expanding lists if necessary. {@link KeyValuePairs}
 * lays out the pairs of a key-value list. Declaration spans can also break, for example before {@code implements}.
 * The rule reports lines that still exceed the limit according to the configured repair policy.
 */
public final class LongLines {

    /**
     * A line is not longer than the maximum line length.
     */
    public static final String LENGTH = "line-length";

    /**
     * The keywords that announce a declaration's type list, a span of guideline 5.
     */
    private static final Set<String> SPAN_KEYWORDS = Set.of("implements", "extends", "permits", "throws");

    /**
     * The precedence of the operators a long line can break before, from the lowest, the conditional's, to the highest,
     * multiplication's: the order of the Java Language Specification's chapter 15.
     */
    private static final Map<Tree.Kind, Integer> PRECEDENCE = Map.ofEntries(
        Map.entry(Tree.Kind.CONDITIONAL_EXPRESSION, 1),
        Map.entry(Tree.Kind.CONDITIONAL_OR, 2),
        Map.entry(Tree.Kind.CONDITIONAL_AND, 3),
        Map.entry(Tree.Kind.OR, 4),
        Map.entry(Tree.Kind.XOR, 5),
        Map.entry(Tree.Kind.AND, 6),
        Map.entry(Tree.Kind.EQUAL_TO, 7),
        Map.entry(Tree.Kind.NOT_EQUAL_TO, 7),
        Map.entry(Tree.Kind.LESS_THAN, 8),
        Map.entry(Tree.Kind.GREATER_THAN, 8),
        Map.entry(Tree.Kind.LESS_THAN_EQUAL, 8),
        Map.entry(Tree.Kind.GREATER_THAN_EQUAL, 8),
        Map.entry(Tree.Kind.INSTANCE_OF, 8),
        Map.entry(Tree.Kind.LEFT_SHIFT, 9),
        Map.entry(Tree.Kind.RIGHT_SHIFT, 9),
        Map.entry(Tree.Kind.UNSIGNED_RIGHT_SHIFT, 9),
        Map.entry(Tree.Kind.PLUS, 10),
        Map.entry(Tree.Kind.MINUS, 10),
        Map.entry(Tree.Kind.MULTIPLY, 11),
        Map.entry(Tree.Kind.DIVIDE, 11),
        Map.entry(Tree.Kind.REMAINDER, 11)
    );

    /**
     * Not instantiable: static members only.
     */
    private LongLines() {
        // Static members only.
    }

    /**
     * The rule.
     *
     * @return the rules of this slice
     */
    public static List<Rule> rules() {
        return List.of(new Rule() {
            @Override
            public String id() {
                return LENGTH;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return new Analysis(layout, false).violations();
            }
        });
    }

    /**
     * Packs existing multiline string concatenations during explicit formatting.
     *
     * @return the formatting-only pass for the line-length rule
     */
    public static Rule formattingRule() {
        return new Rule() {
            @Override
            public String id() {
                return LENGTH;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return StringLiteralReflow.formattingViolations(layout);
            }
        };
    }

    /**
     * The floor of each line under guideline 5: the width of the widest line that breaking every candidate of the line
     * would leave, counting code only. A line without code, or one that starts inside a multi-line token, is its own
     * floor. No limit below a line's floor can make the line fit without changing its code.
     *
     * @param layout a file's layout
     *
     * @return the floor of each line, in the order of {@link Layout#lines()}
     */
    public static int[] floors(Layout layout) {
        Analysis analysis = new Analysis(layout, true);
        List<Layout.Line> lines = layout.lines();
        int[] floors = new int[lines.size()];
        for (int i = 0; i < floors.length; i++) {
            Layout.Line line = lines.get(i);
            floors[i] = line.insideToken() || !line.hasCode() ? layout.length(line) : analysis.narrowest(line, true);
        }
        return floors;
    }

    /**
     * One file's long lines, with the blocks that open and close on each line indexed by line number.
     */
    private static final class Analysis {

        private final Layout layout;
        private final Structure structure;
        private final Map<Integer, List<Layout.Block>> sameLineBlocks = new HashMap<>();
        private final Map<Integer, List<Layout.Block>> continuedBlocks = new HashMap<>();
        private final Map<Integer, Body> bodies = new HashMap<>();
        private final Map<Layout.Line, Integer> narrowestWithComments = new IdentityHashMap<>();
        private final Map<Layout.Line, Integer> narrowestCodeOnly = new IdentityHashMap<>();

        /**
         * The statements whose expression parentheses can wrap, by the line that begins them and holds the anchor of
         * the parentheses, {@code return} or the assignment's operator, when the expression starts on that line too.
         */
        private final Map<Integer, Parentheses.Site> wraps = new HashMap<>();

        /**
         * The operators a long line can break before, by their first token: those whose left operand ends on their
         * line.
         */
        private final Map<Token, Operator> operators = new IdentityHashMap<>();

        /**
         * The expression each operator's expression is a part of, by the operator's expression.
         */
        private final Map<Tree, Tree> parents = new IdentityHashMap<>();

        /**
         * The commas after the keys of key-value lists, where the expanded form does not break.
         */
        private final Set<Token> keyCommas;

        /**
         * Measuring floors, which never reads the maximum line length, so that it can be chosen from them.
         */
        private final boolean measuring;

        /**
         * Indexes a file's blocks by the lines they open on, and finds the bodies that bracing can introduce.
         *
         * @param layout the file's layout
         * @param measuring whether floors are measured, which never reads the maximum line length
         */
        Analysis(Layout layout, boolean measuring) {
            this.layout = layout;
            this.measuring = measuring;
            this.structure = new Structure(layout);
            this.keyCommas = KeyValuePairs.keyCommas(layout);
            for (Layout.Block block : layout.blocks()) {
                if (block.openLine() == block.closeLine()) {
                    sameLineBlocks.computeIfAbsent(block.openLine(), line -> new ArrayList<>()).add(block);
                } else if (
                    layout.next(block.open()) != block.close() && layout.lineOf(
                        layout.next(block.open())
                    ).number() == block.openLine()
                ) {
                    continuedBlocks.computeIfAbsent(block.openLine(), line -> new ArrayList<>()).add(block);
                }
            }
            findBodies();
            findOperators();
            for (Parentheses.Site site : Parentheses.sites(layout)) {
                Layout.Line line = layout.lineOf(site.anchor());
                Token lead = line.first();
                // Invariant: The significant anchor belongs to this line. An absent or later lead would preclude
                // wrapping.
                assert lead != null && lead.start() <= site.anchor().start() : "An anchor follows its line lead";
                if (
                    structure.place(lead).unitFirst() == site.unitFirst()
                    && layout.lineOf(site.first()) == line && Parentheses.edits(layout, site) != null
                ) {
                    wraps.putIfAbsent(line.number(), site);
                }
            }
        }

        /**
         * A block that can be introduced: the body of an {@code if}, {@code else}, {@code for}, or {@code while} that
         * is a single statement on its header's line, with no code after it on the line.
         *
         * @param headerEnd the last token of the header, after which the opening brace goes
         * @param first the body's first token
         * @param end the offset after the body and any comment that trails it, where the closing brace goes
         */
        private record Body(Token headerEnd, Token first, int end) {
        }

        /**
         * An operator a long line can break before.
         *
         * @param first
         *     its first token
         *
         * @param last
         *     its last token, the same unless it is written as several, such as {@code >>}
         *
         * @param before
         *     the left operand's last token
         *
         * @param precedence
         *     its precedence, lower for operators that bind less tightly
         *
         * @param right
         *     the right operand
         *
         * @param group
         *     what breaks together with it: the expression, so that a conditional breaks before both its {@code ?} and
         *     its {@code :}
         */
        private record Operator(Token first, Token last, Token before, int precedence, Tree right, Tree group) {
        }

        /**
         * Finds the operators a long line can break before: binary operators, {@code instanceof}, and the {@code ?} and
         * {@code :} of a conditional expression, each on the line where its left operand ends.
         */
        private void findOperators() {
            SourceModel model = layout.model();
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitBinary(BinaryTree tree, Void unused) {
                    operator(tree, tree.getLeftOperand(), tree.getRightOperand());
                    return super.visitBinary(tree, unused);
                }

                @Override
                public Void visitInstanceOf(InstanceOfTree tree, Void unused) {
                    operator(
                        tree, tree.getExpression(), tree.getPattern() != null ? tree.getPattern() : tree.getType()
                    );
                    return super.visitInstanceOf(tree, unused);
                }

                @Override
                public Void visitConditionalExpression(ConditionalExpressionTree tree, Void unused) {
                    operator(tree, tree.getCondition(), tree.getTrueExpression());
                    operator(tree, tree.getTrueExpression(), tree.getFalseExpression());
                    return super.visitConditionalExpression(tree, unused);
                }

                private void operator(Tree tree, Tree left, Tree right) {
                    int precedence = PRECEDENCE.get(tree.getKind());
                    parents.put(tree, getCurrentPath().getParentPath().getLeaf());
                    // The successfully parsed expression supplies both operands and the operator between them.
                    Token before = model.lastToken(left);
                    Token after = model.firstToken(right);
                    Token first = layout.next(before);
                    Token last = layout.previous(after);
                    if (
                        layout.lineOf(first) != layout.lineOf(before) || Lists.breakAfter(layout, before, first) < 0
                    ) {
                        return;
                    }
                    operators.put(first, new Operator(first, last, before, precedence, right, tree));
                }
            }.scan(model.unit(), null);
        }

        /**
         * The breaks before the operator of lowest precedence on a line's own level, outside the blocks that open on
         * it. Of several, the break goes before the last one that leaves the line before it within the limit, so that
         * the first line fits and the rest stays together. A fitting literal can move with the next term. When no
         * break leaves the first line fitting, choose the first. A conditional breaks before both its {@code ?}
         * and its {@code :}. Each new line continues the unit of the line, at its continuation indentation, or at the
         * unit's indentation in a block that holds the unit alone, as a condition between parentheses. When a returned
         * or assigned expression breaks at an operator, its parentheses and the operator breaks are placed together.
         * {@code null} when the line has no eligible operator or a competing block takes priority.
         *
         * @param line the line
         * @param terminator the file's line terminator
         * @param site the return or assignment parentheses that can be introduced, if any
         * @param competingBlock the next eligible block when block breaks alone can fit the line, if any
         */
        private List<Edit> operatorBreaks(
            Layout.Line line, String terminator, Parentheses.Site site, Layout.Block competingBlock
        ) {
            List<Operator> level = levelOperators(line);
            int max = layout.config().maxLineLength();
            int innerWidth = layout.width(line.indentation()) + layout.config().unitWidth();
            Operator chosen = lowestOperator(level, site, innerWidth);
            if (chosen == null || competingBlock != null && !withinExpression(chosen, competingBlock)) {
                return null;
            }
            boolean wrapExpression = wrapsOperator(site, chosen);
            List<Edit> expressionWrap = wrapExpression ? Parentheses.edits(layout, site) : List.of();
            if (
                wrapExpression && startsWithLiteral(chosen, site.first()) && layout.lineOf(site.last()) == line
                && layout.visualColumn(site.first().start(), site.last().end(), innerWidth) <= max
            ) {
                return expressionWrap;
            }
            if (competingBlock != null && operatorFloor(line, false, wrapExpression) > max) {
                return null;
            }
            List<Edit> wrap = wrapOperand(line, chosen, terminator);
            if (wrap != null) {
                return wrap;
            }
            int width = wrapExpression ? innerWidth : continuationColumn(line);
            chosen = keepLiteralWithNextTerm(line, level, chosen, width, wrapExpression ? site : null);
            String indentation = layout.indentation(width);
            List<Edit> edits = new ArrayList<>(expressionWrap);
            for (Operator operator : level) {
                if (operator.group() == chosen.group()) {
                    edits.add(new Edit(
                        Lists.breakAfter(layout, operator.before(), operator.first()),
                        operator.first().start(),
                        terminator + indentation
                    ));
                }
            }
            return edits;
        }

        /**
         * The operators on a line's own level: those outside the blocks that open on the line.
         *
         * @param line the line
         *
         * @return the operators, in line order
         */
        private List<Operator> levelOperators(Layout.Line line) {
            List<Operator> level = new ArrayList<>();
            for (
                Token token = line.first(); token != null && token.start() < line.contentEnd(); token = layout.next(
                    token
                )
            ) {
                Operator operator = operators.get(token);
                Layout.Block block = structure.block(token);
                // Invariant: Registration requires an earlier operand on the same line. Otherwise there is no line to
                // split here.
                assert operator == null || token != line.first() : "An operator follows its operand on this line";
                if (operator == null || block != null && block.openLine() == line.number()) {
                    continue;
                }
                level.add(operator);
            }
            return level;
        }

        /**
         * Of the operators of lowest precedence, the last one before which a break leaves the line before it within
         * the limit, or the first one when none does.
         *
         * @param level the operators on the line's own level
         * @param site the return or assignment parentheses that can be introduced, if any
         * @param innerWidth the indentation of a wrapped expression's first line, in columns
         *
         * @return the operator to break before, or {@code null} when the level has none
         */
        private Operator lowestOperator(List<Operator> level, Parentheses.Site site, int innerWidth) {
            int lowest = level.stream().mapToInt(Operator::precedence).min().orElse(Integer.MAX_VALUE);
            Operator first = null;
            Operator fitting = null;
            int max = layout.config().maxLineLength();
            for (Operator operator : level) {
                if (operator.precedence() != lowest) {
                    continue;
                }
                first = first == null ? operator : first;
                int end = Lists.breakAfter(layout, operator.before(), operator.first());

                int width = (
                    wrapsOperator(site, operator) ? layout.visualColumn(site.first().start(), end, innerWidth)
                    : layout.visualColumn(end)
                );

                fitting = width <= max ? operator : fitting;
            }
            return fitting != null ? fitting : first;
        }

        /**
         * Tests whether an operator's left operand is a literal at the start of the expression or line.
         *
         * @param operator the operator to test
         * @param first the expected first token of the literal
         *
         * @return whether the literal starts there
         */
        private boolean startsWithLiteral(Operator operator, Token first) {
            return (
                operator.group() instanceof BinaryTree binary && binary.getLeftOperand() instanceof LiteralTree
                && layout.model().firstToken(binary.getLeftOperand()) == first
            );
        }

        /**
         * Tests whether the site's parentheses would enclose the operator.
         *
         * @param site the expression to wrap, if available
         * @param operator the operator to test
         *
         * @return whether the operator is inside the expression
         */
        private static boolean wrapsOperator(Parentheses.Site site, Operator operator) {
            return (
                site != null && site.first().start() <= operator.before().start()
                && operator.last().end() < site.last().end()
            );
        }

        /**
         * Finds the indentation of an operator continuation at the line's current level.
         *
         * @param line the line to break
         *
         * @return the continuation column
         */
        private int continuationColumn(Layout.Line line) {
            Structure.Place place = structure.place(line.first());
            int width = layout.width(layout.lineOf(place.unitFirst()).indentation());
            if (!Indentation.holdsOneUnit(layout, structure, place)) {
                width += layout.config().continuationUnits() * layout.config().unitWidth();
            }
            return width;
        }

        /**
         * Tests whether a delimiter pair belongs to an operand of the operator expression at this level.
         *
         *
         * @param operator the operator that would take the break
         * @param block the delimiter pair that could open instead
         *
         * @return whether the operator expression encloses the delimiter pair
         */
        private boolean withinExpression(Operator operator, Layout.Block block) {
            Tree expression = operator.group();
            while (parents.containsKey(parents.get(expression))) {
                expression = parents.get(expression);
            }
            Token first = layout.model().firstToken(expression);
            Token last = layout.model().lastToken(expression);

            return first.start() <= block.open().start() && block.close().end() <= last.end();
        }

        /**
         * Moves a break before a literal operand when the literal and following term fit together. Only consecutive
         * binary operators in the same chain qualify, and comments between the literal and its operators keep the
         * original break. The AST and tokens stay in their original order.
         *
         * @param line the line to break
         * @param level the operators eligible on the line in source order
         * @param chosen the operator initially chosen for the break
         * @param indentation the column of the new line's first token
         * @param site the expression to wrap in parentheses, if any
         *
         * @return the operator to break before
         */
        private Operator keepLiteralWithNextTerm(
            Layout.Line line, List<Operator> level, Operator chosen, int indentation, Parentheses.Site site
        ) {
            Token last = layout.model().lastToken(chosen.right());
            if (layout.lineOf(last) != line) {
                return chosen;
            }
            Token after = layout.next(last);
            int end = line.contentEnd();
            // Invariant: A written operand has an operator, separator or terminator after it. An incomplete operand
            // would keep the original line width.
            assert after != null : "The written operand has a significant successor";
            if (layout.lineOf(after) == line && operators.containsKey(after)) {
                end = Lists.breakAfter(layout, last, after);
            }
            if (site != null) {
                end = Math.min(end, site.last().end());
            }
            Token first = site == null ? line.first() : site.first();
            for (int index = level.indexOf(chosen) - 1; index >= 0; index--) {
                Operator previous = level.get(index);
                Token literal = layout.next(previous.last());
                if (
                    !(chosen.group() instanceof BinaryTree binary) || binary.getLeftOperand() != previous.group()
                    || previous.precedence() != chosen.precedence() || !(previous.right() instanceof LiteralTree)
                ) {
                    break;
                }
                // Invariant: Registration puts the chosen operator and its left operand's last token on this line.
                // If the literal were off line, the planner would leave the original split in place.
                assert layout.lineOf(literal) == line : "The left operand's terminal literal is on the operator line";
                if (
                    commentBetween(previous.last(), literal) || commentBetween(chosen.before(), chosen.first())
                    || startsWithLiteral(previous, first)
                    || layout.visualColumn(previous.first().start(), end, indentation) > layout.config().maxLineLength()
                ) {
                    break;
                }
                chosen = previous;
            }
            return chosen;
        }

        /**
         * The parentheses that hold an operand of an operator of lower precedence than the one a line would break
         * before, when that operator is on another line already: the line is then a part of that operand, and it breaks
         * as a block of its own, {@code (} ending the line it opens on and {@code )} beginning a line, at that line's
         * indentation, rather than continuing at an operator of a precedence that the lines around it do not share.
         * The parentheses group what the operator of lower precedence groups already, so they cannot change how the
         * expression is evaluated. {@code null} when the operator has no such operand, or the operand begins on
         * another line.
         *
         * @param line the line
         * @param chosen the operator the line would break before
         * @param terminator the file's line terminator
         */
        private List<Edit> wrapOperand(Layout.Line line, Operator chosen, String terminator) {
            Tree operand = chosen.group();
            Tree parent = parents.get(operand);
            // Invariant: findOperators indexes a parent for every precedence kind it visits. Without a parent, decline
            // wrapping.
            assert parent != null : "The selected operator has an indexed parent";
            while (
                PRECEDENCE.containsKey(parent.getKind()) && PRECEDENCE.get(parent.getKind()) >= chosen.precedence()
            ) {
                operand = parent;
                parent = parents.get(parent);
                // Invariant: This iteration reached another indexed precedence kind. A missing parent would end the
                // search.
                assert parent != null : "Each enclosing operator has an indexed parent";
            }
            if (!PRECEDENCE.containsKey(parent.getKind())) {
                return null;
            }
            Token first = layout.model().firstToken(operand);
            Token last = layout.model().lastToken(operand);
            if (layout.lineOf(first) != line) {
                return null;
            }
            String inner = layout.indentation(layout.width(line.indentation()) + layout.config().unitWidth());
            return List.of(
                Edit.insert(first.start(), "(" + terminator + inner),
                Edit.insert(last.end(), terminator + line.indentation() + ")")
            );
        }

        /**
         * Finds each statement body that is not a block and ends its header's line, which repair can brace as a block
         * of its own when its line is too long.
         */
        private void findBodies() {
            new BodyFinder().scan(layout.model().unit(), null);
        }

        /**
         * Visits the bodies of {@code if}, {@code else}, and loop statements for {@link #findBodies}.
         */
        private final class BodyFinder extends TreeScanner<Void, Void> {

            @Override
            public Void visitIf(IfTree statement, Void unused) {
                body(statement.getThenStatement());
                if (statement.getElseStatement() != null && !(statement.getElseStatement() instanceof IfTree)) {
                    body(statement.getElseStatement());
                }
                return super.visitIf(statement, unused);
            }

            @Override
            public Void visitForLoop(ForLoopTree loop, Void unused) {
                body(loop.getStatement());
                return super.visitForLoop(loop, unused);
            }

            @Override
            public Void visitEnhancedForLoop(EnhancedForLoopTree loop, Void unused) {
                body(loop.getStatement());
                return super.visitEnhancedForLoop(loop, unused);
            }

            @Override
            public Void visitWhileLoop(WhileLoopTree loop, Void unused) {
                body(loop.getStatement());
                return super.visitWhileLoop(loop, unused);
            }

            /**
             * Records a body that is neither a block nor empty and that ends its header's line, with no comment
             * between them. The outer body wins when bodies nest on one line.
             *
             * @param body the body
             */
            private void body(StatementTree body) {
                if (body instanceof BlockTree || body instanceof EmptyStatementTree) {
                    return;
                }
                SourceModel model = layout.model();
                Token first = model.firstToken(body);
                Token last = model.lastToken(body);
                Token headerEnd = model.previousSignificant(first);
                Layout.Line line = layout.lineOf(first);
                if (
                    layout.lineOf(headerEnd) != line || layout.lineOf(
                        last
                    ) != line || line.last() != last
                    || commentBetween(headerEnd, first)
                ) {
                    return;
                }
                bodies.merge(
                    line.number(),
                    new Body(headerEnd, first, trailingCommentEnd(last)),
                    (a, b) -> {
                        // Invariant: The walk registers the outer body first. With another order compare starts
                        // before choosing.
                        assert a.first().start() < b.first().start() : "The earlier body contains the new body";
                        return a;
                    }
                );
            }
        }

        /**
         * Where a body ends together with the comments that trail it on its line, which a closing brace follows.
         *
         * @param last the body's last token
         *
         * @return the end of the last trailing comment, or of the body when none trails it
         */
        private int trailingCommentEnd(Token last) {
            SourceModel model = layout.model();
            int end = last.end();
            for (int k = last.index() + 1; ; k++) {
                // Invariant: An executable body has a later enclosing token. At EOF this scan would stop with
                // its last comment.
                assert k < model.tokens().size() : "A written executable body has a later significant boundary";
                Token next = model.tokens().get(k);
                if (next.kind() == TokenKind.LINE_TERMINATOR || !next.kind().isTrivia()) {
                    return end;
                }
                if (next.kind().isComment()) {
                    end = next.end();
                }
            }
        }

        /**
         * The line-length findings of the file, each with the next step that repairs it, or none.
         *
         * @return the violations
         */
        List<Violation> violations() {
            List<Violation> violations = new ArrayList<>();
            int max = layout.config().maxLineLength();
            int[] fixed = null;
            Map<Integer, Edit> strings = null;
            CommentReflow comments = null;
            for (Layout.Line line : layout.lines()) {
                int length = layout.length(line);
                if (length <= max || line.isBlank(layout.text()) || fixedExemption(layout, line) != null) {
                    continue;
                }
                if (!line.hasCode() || line.insideToken()) {
                    fixed = fixed == null ? FileStatistics.nonCodeFloors(layout) : fixed;
                    if (!commentSubjectToLimit(fixed[line.number() - 1], max)) {
                        continue;
                    }
                }
                String message = "The line is " + length + " columns long; the maximum is " + max;
                if (!line.hasCode()) {
                    comments = comments == null ? new CommentReflow(layout) : comments;
                    violations.add(comment(line, message, comments.at(line)));
                    continue;
                }
                List<Edit> move = line.insideToken() ? null : moveComment(line, max);
                if (move != null) {
                    violations.add(Violation.repairable(
                        layout,
                        LENGTH,
                        line.start(),
                        line.contentEnd(),
                        message + "; its code fits, so the comment that ends it moves to the line before",
                        move
                    ));
                    continue;
                }
                if (strings == null) {
                    strings = StringLiteralReflow.edits(layout);
                }
                Edit reflow = strings.get(line.number());
                if (reflow != null) {
                    violations.add(Violation.repairable(
                        layout,
                        LENGTH,
                        line.start(),
                        line.contentEnd(),
                        message + "; its constant string expression can be reflowed without changing its value",
                        List.of(reflow)
                    ));
                    continue;
                }
                List<Edit> step = line.insideToken() ? null : step(line);
                boolean fits = step != null && narrowest(line, false) <= max;
                boolean repair = step != null && (
                    fits || layout.config().unfittable() != Configuration.Unfittable.UNCHANGED
                );
                if (step != null && !fits) {
                    message += "; no candidate break makes it fit";
                }
                violations.add(
                    repair
                    ? Violation.repairable(layout, LENGTH, line.start(), line.contentEnd(), message, step)
                    : Violation.unrepairable(layout, LENGTH, line.start(), line.contentEnd(), message)
                );
            }
            return violations;
        }

        /**
         * The finding of a long comment line: repairable when comment reflow rewraps its paragraph, and otherwise
         * explained by why the comment's text stays as written.
         *
         * @param line the line
         * @param message what is wrong
         * @param outcome comment reflow's edit or reason
         *
         * @return the violation
         */
        private Violation comment(Layout.Line line, String message, CommentReflow.Outcome outcome) {
            if (outcome.edit() != null) {
                return Violation.repairable(
                    layout,
                    LENGTH,
                    line.start(),
                    line.contentEnd(),
                    message + "; its comment text can be rewrapped between words",
                    List.of(outcome.edit())
                );
            }
            Finding finding = layout.finding(
                LENGTH,
                line.start(),
                line.contentEnd(),
                message + "; comment text is not rewrapped: " + outcome.reason().detail(),
                false
            );
            return new Violation(finding.withTopic(outcome.reason().topic()), List.of());
        }

        /**
         * The edits that move the comments that end a long line to a line of their own, or {@code null} when that does
         * not apply. It applies when the line's code fits without them and they fit on a line of their own. They never
         * leave the block they are in:
         * <ul>
         *   <li>After an opening marker that ends the line, they belong to the block it opens, and become its first
         *   line.</li>
         *   <li>Otherwise they belong to the unit of their block that the line's code ends, such as the statement that
         *   {@code });} ends, and move before that unit's first line, which may be lines above, after a blank line
         *   unless a blank line, a comment, or the opening marker of the block precedes it already.</li>
         *   <li>When that unit does not begin its line, the line is split first, after the opening marker of the block
         *   that begins earlier on it, or before the unit; a later pass then moves the comments.</li>
         * </ul>
         *
         * @param line the line
         * @param max the maximum line length
         */
        private List<Edit> moveComment(Layout.Line line, int max) {
            Token last = line.last();
            int end = last.end();
            int commentsStart = -1;
            for (int k = last.index() + 1; k < layout.model().tokens().size(); k++) {
                Token token = layout.model().tokens().get(k);
                if (token.start() >= line.contentEnd()) {
                    break;
                }
                if (token.kind().isComment()) {
                    if (token.kind() == TokenKind.DOC_COMMENT || token.end() > line.contentEnd()) {
                        return null;
                    }
                    commentsStart = commentsStart < 0 ? token.start() : commentsStart;
                    end = token.end();
                } else if (token.kind() != TokenKind.WHITESPACE) {
                    return null;
                }
            }
            if (commentsStart < 0 || layout.visualColumn(last.end()) > max) {
                return null;
            }
            String comments = layout.text().substring(commentsStart, end);
            String terminator = layout.model().lineTerminatorAt(line.start());
            Layout.Block opened = layout.opened(last);
            if (opened != null) {
                // Invariant: The opener is last on this line. A same-line pair would require the ordinary comment
                // placement path.
                assert opened.multiline() : "A last-token opener has its significant closer on a later line";
                String inner = layout.indentation(layout.width(line.indentation()) + layout.config().unitWidth());
                if (layout.width(inner) + comments.length() > max) {
                    return null;
                }
                return List.of(new Edit(last.end(), end, terminator + inner + comments));
            }
            Token anchor = last;
            if (last.value().equals(",")) {
                anchor = layout.previous(last);
                // Invariant: A comma follows an item or the opener of an empty array initializer. A leading
                // separator would have to act as its own anchor.
                assert anchor != null : "A legal comma has a significant predecessor";
            }
            while (layout.closed(anchor) != null) {
                anchor = layout.closed(anchor).open();
            }
            Structure.Place place = structure.place(anchor);
            Token unitFirst = place.unitFirst();
            Layout.Line target = layout.lineOf(unitFirst);
            if (target.insideToken()) {
                return null;
            }
            if (target.start() + target.indentation().length() != unitFirst.start()) {
                return split(place, unitFirst, target, terminator);
            }
            if (layout.width(target.indentation()) + comments.length() > max) {
                return null;
            }
            String blank = (
                needsBlankBefore(target)
                ? (
                    layout.config().blankLines() == Configuration.BlankLines.INDENTED ? target.indentation() : ""
                ) + terminator
                : ""
            );
            return List.of(
                Edit.insert(target.start(), blank + target.indentation() + comments + terminator),
                new Edit(last.end(), end, "")
            );
        }

        /**
         * The break that lets a unit begin its line, so that a comment can move before it: after the opening marker of
         * the unit's block when that block opens on the unit's line, otherwise before the unit. {@code null} when a
         * comment is in the way.
         *
         * @param place where the token stands
         * @param unitFirst the unit's first token
         * @param target the line to move before
         * @param terminator the file's line terminator
         */
        private List<Edit> split(Structure.Place place, Token unitFirst, Layout.Line target, String terminator) {
            Layout.Block block = place.block();
            Token after;
            String indentation;
            if (block != null && !place.pseudo() && block.openLine() == target.number()) {
                after = block.open();
                indentation = layout.indentation(layout.width(target.indentation()) + layout.config().unitWidth());
            } else {
                after = layout.previous(unitFirst);
                indentation = target.indentation();
            }
            if (after == null) {
                return null;
            }
            Token next = layout.next(after);
            for (int k = after.index() + 1; k < next.index(); k++) {
                if (layout.model().tokens().get(k).kind().isComment()) {
                    return null;
                }
            }
            return List.of(new Edit(after.end(), next.start(), terminator + indentation));
        }

        /**
         * Whether a comment moved before a line needs a blank line before it.
         *
         * @param line the line
         */
        private boolean needsBlankBefore(Layout.Line line) {
            if (line.number() == 1) {
                return false;
            }
            Layout.Line previous = layout.line(line.number() - 1);
            if (previous.isBlank(layout.text()) || !previous.hasCode() || previous.insideToken()) {
                return false;
            }
            Token end = previous.last();
            // Invariant: Layout rejects unmatched openers. Without a real pair the marker could not stand in for a
            // blank line.
            assert end.role() != Role.OPEN || layout.opened(end) != null : "A significant opener has a paired block";
            return end.role() != Role.OPEN && !end.value().equals(
                "->"
            ) && !end.value().equals(
                ":"
            );
        }

        /**
         * The next candidate break for a long line, as edits, or {@code null} when none is left.
         *
         * @param line the line
         */
        private List<Edit> step(Layout.Line line) {
            List<Layout.Block> candidates = candidates(line, true);
            String indentation = line.indentation();
            String inner = layout.indentation(layout.width(indentation) + layout.config().unitWidth());
            String terminator = layout.model().lineTerminatorAt(line.start());
            Body body = bodies.get(line.number());
            if (body != null && candidates.stream().noneMatch(block -> encloses(block, body))) {
                return List.of(
                    new Edit(body.headerEnd().end(), body.first().start(), " {" + terminator + inner),
                    Edit.insert(body.end(), terminator + indentation + "}")
                );
            }
            List<Token> later = laterAnnotations(line);
            if (!later.isEmpty()) {
                List<Edit> edits = new ArrayList<>();
                for (Token start : later) {
                    edits.add(new Edit(layout.previous(start).end(), start.start(), terminator + indentation));
                }
                return edits;
            }
            Token annotations = annotationRunEnd(line);
            if (annotations != null && !candidates.isEmpty() && candidates.get(0).close().end() <= annotations.end()) {
                return List.of(new Edit(annotations.end(), layout.next(annotations).start(), terminator + indentation));
            }
            Parentheses.Site site = wraps.get(line.number());
            boolean blocksFit = widest(line, false, false, false, true) <= layout.config().maxLineLength();
            Layout.Block competingBlock = blocksFit && !candidates.isEmpty() ? candidates.get(0) : null;
            List<Edit> breaks = operatorBreaks(line, terminator, site, competingBlock);
            if (breaks != null) {
                return breaks;
            }
            if (site != null && !blocksFit) {
                return Parentheses.edits(layout, site);
            }
            if (!candidates.isEmpty()) {
                return openBlock(line, candidates.get(0), terminator, indentation, inner);
            }
            Token keyword = spanKeyword(line);
            if (keyword != null) {
                return List.of(new Edit(layout.previous(keyword).end(), keyword.start(), terminator + indentation));
            }
            Token annotationEnd = annotationRunEnd(line);
            if (annotationEnd != null) {
                return List.of(
                    new Edit(annotationEnd.end(), layout.next(annotationEnd).start(), terminator + indentation)
                );
            }
            Token lead = spanLead(line);
            if (lead != null) {
                return spanEdits(line, lead, terminator, inner);
            }
            return null;
        }

        /**
         * Opens a block across lines: its content starts a line of its own one level in, and, when the block also
         * closes on this line, its closing marker starts the next one. Content too long for one line puts each list
         * element on its own line, except a key's value, which stays with its key.
         *
         * @param line the line
         * @param block the block to open
         * @param terminator the line terminator to use
         * @param indentation the line's indentation
         * @param inner the indentation one level in
         *
         * @return the edits
         */
        private List<Edit> openBlock(
            Layout.Line line, Layout.Block block, String terminator, String indentation, String inner
        ) {
            Token first = layout.next(block.open());
            Token last = layout.previous(block.close());
            List<Edit> edits = new ArrayList<>();
            edits.add(new Edit(block.open().end(), first.start(), terminator + inner));
            if (block.closeLine() != line.number()) {
                return edits;
            }
            int contentWidth = layout.width(inner) + (last.end() - first.start());
            if (contentWidth > layout.config().maxLineLength()) {
                for (Token token = first; token != block.close(); token = layout.next(token)) {
                    if (
                        token.value().equals(",") && structure.block(token) == block && layout.next(
                            token
                        ) != block.close()
                        && !keyCommas.contains(token)
                    ) {
                        int at = Lists.breakAfter(layout, token, layout.next(token));
                        if (at >= 0) {
                            edits.add(new Edit(at, layout.next(token).start(), terminator + inner));
                        }
                    }
                }
            }
            edits.add(new Edit(last.end(), block.close().start(), terminator + indentation));
            edits.addAll(separateFollowingClosers(line, block.close(), terminator));
            return edits;
        }

        /**
         * The blocks a long line can open: brackets that open and close on the line, around content, and brackets that
         * open on the line, close on a later one, and have code after them on the line; never with a comment just
         * inside them. With {@code outermostOnly}, only the outermost are candidates, rightmost first; the blocks
         * inside one become candidates on its content line, once it is opened. A block that continues past the line
         * holds everything after its opening marker, so it comes before the blocks inside it.
         *
         * @param line the line
         * @param outermostOnly whether only the outermost candidates count
         */
        private List<Layout.Block> candidates(Layout.Line line, boolean outermostOnly) {
            List<Layout.Block> candidates = new ArrayList<>();
            for (Layout.Block block : sameLineBlocks.getOrDefault(line.number(), List.of())) {
                Token first = layout.next(block.open());
                if (
                    first == block.close() || commentBetween(block.open(), first) || commentBetween(
                        layout.previous(block.close()), block.close()
                    )
                ) {
                    continue;
                }
                candidates.add(block);
            }
            for (Layout.Block block : continuedBlocks.getOrDefault(line.number(), List.of())) {
                if (!commentBetween(block.open(), layout.next(block.open())) && (measuring || laterLinesFit(block))) {
                    candidates.add(block);
                }
            }
            if (!outermostOnly) {
                return candidates;
            }
            List<Layout.Block> sorted = new ArrayList<>(candidates);
            sorted.sort(Comparator.comparingInt((Layout.Block block) -> block.open().start()));
            List<Layout.Block> outermost = new ArrayList<>();
            int outerEnd = -1;
            for (Layout.Block block : sorted) {
                if (block.open().start() < outerEnd) {
                    continue;
                }
                outermost.add(block);
                outerEnd = block.close().end();
            }
            outermost.sort(Comparator.comparingInt((Layout.Block block) -> block.open().start()).reversed());
            return outermost;
        }

        /**
         * Whether opening a block that continues past its line keeps its first element's later lines fittable. Opening
         * the block moves that element to a line of its own, one unit deeper, and its continuation lines follow it; the
         * element ends at the first separator of the block that ends a line, or at the block's closing marker. A later
         * line one unit deeper must fit, or be one that its own candidate breaks can make fit.
         *
         * @param block the block
         */
        private boolean laterLinesFit(Layout.Block block) {
            int max = layout.config().maxLineLength();
            int unit = layout.config().unitWidth();
            for (int number = block.openLine() + 1; number <= block.closeLine(); number++) {
                Layout.Line later = layout.line(number);
                if (!later.hasCode() || later.insideToken()) {
                    continue;
                }
                Token before = layout.previous(later.first());
                // Invariant: Each visited code line follows the opener. Without a predecessor only the closer could end
                // the scan.
                assert before != null : "A code line after an opener has an earlier significant token";
                if (
                    later.first() == block.close() || (
                        before.value().equals(",") || before.value().equals(";")
                    )
                    && structure.block(before) == block
                ) {
                    return true;
                }
                if (layout.length(later) + unit > max && narrowest(later, false) + unit > max) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Guideline 3 for the closing markers that follow an opened block's closing marker on its line: they close
         * blocks opened on earlier lines, so they may not share the new closing line. Each group of them, closing
         * blocks opened on one line, gets a line of its own at that line's indentation.
         *
         * @param line the line
         * @param close the closing marker
         * @param terminator the file's line terminator
         */
        private List<Edit> separateFollowingClosers(Layout.Line line, Token close, String terminator) {
            List<Edit> edits = new ArrayList<>();
            Token previous = close;
            int previousOpenLine = line.number();
            for (
                Token next = layout.next(close); next != null && next.start() < line.contentEnd(); next = layout.next(
                    next
                )
            ) {
                Layout.Block outer = layout.closed(next);
                if (outer == null || commentBetween(previous, next)) {
                    break;
                }
                if (outer.openLine() != previousOpenLine) {
                    edits.add(
                        new Edit(previous.end(), next.start(), terminator + layout.line(outer.openLine()).indentation())
                    );
                    previousOpenLine = outer.openLine();
                }
                previous = next;
            }
            return edits;
        }

        /**
         * Whether a block on the line holds the whole statement whose body could be braced. Otherwise the body is the
         * rightmost outermost candidate, because it ends the line: blocks inside it are nested in it, and the others
         * lie to its left.
         *
         * @param block the block
         * @param body the body
         */
        private static boolean encloses(Layout.Block block, Body body) {
            return block.open().start() < body.headerEnd().start() && body.end() <= block.close().start();
        }

        /**
         * The last annotation of a declaration's leading annotations, when code of the declaration follows on the line.
         *
         * @param line the line
         */
        private Token annotationRunEnd(Layout.Line line) {
            for (
                Token token = line.first(); token != null && token.start() < line.contentEnd(); token = layout.next(
                    token
                )
            ) {
                if (!endsDeclarationAnnotation(token)) {
                    continue;
                }
                Token next = layout.next(token);
                // Invariant: A modifier annotation belongs to a following declaration. An incomplete declaration
                // could not supply an annotation boundary.
                assert next != null : "A modifier annotation has a significant successor";
                if (
                    next.start() < line.contentEnd() && !startsAnnotation(next) && !commentBetween(
                        token, next
                    )
                ) {
                    return token;
                }
            }
            return null;
        }

        /**
         * The starts of the second and later annotations of a line that holds nothing but a declaration's annotations,
         * or an empty list. Such a line breaks between its annotations before any annotation's arguments are spread,
         * since an annotation's arguments are spread only when the annotation alone does not fit (guideline 5).
         *
         * @param line the line
         */
        private List<Token> laterAnnotations(Layout.Line line) {
            Token first = line.first();
            // Invariant: step passes code-bearing lines outside multiline tokens. Ineligible lines would yield no
            // candidates.
            assert first != null && !line.insideToken() : "Annotation planning starts on a code line outside a token";
            if (!startsAnnotation(first)) {
                return List.of();
            }
            List<Token> starts = new ArrayList<>();
            for (Token token = first; token != null && token.start() < line.contentEnd(); token = layout.next(token)) {
                if (!endsDeclarationAnnotation(token)) {
                    continue;
                }
                Token next = layout.next(token);
                // Invariant: A following declaration supplies a successor. An incomplete prefix could keep only
                // the annotation starts already collected.
                assert next != null : "A modifier annotation is followed by more syntax";
                if (next.start() >= line.contentEnd()) {
                    return starts;
                }
                if (!startsAnnotation(next) || commentBetween(token, next)) {
                    return List.of();
                }
                starts.add(next);
                token = next;
            }
            return List.of();
        }

        /**
         * The keyword that begins a line and announces a list of types that continues on the line, such as
         * {@code implements A, B}, or {@code null}. The list acts as a block whose delimiters take no space.
         *
         * @param line the line
         */
        private Token spanLead(Layout.Line line) {
            Token first = line.first();
            // Invariant: Both callers already require code. A blank line would yield no leading keyword.
            assert first != null : "Type-list planning starts on a code-bearing line";
            if (!isSpanKeyword(first)) {
                return null;
            }
            Token next = layout.next(first);
            // Defensive decision: A truncated clause must not contribute a width candidate.
            if (next == null || next.value().equals("{")) {
                // Unreachable defensive path: Every type clause starts with a type before the body or terminator.
                return null;
            }
            return next.start() < line.contentEnd() ? first : null;
        }

        /**
         * Whether a token is a comma of the type list that a keyword announces.
         *
         * @param token the token
         * @param lead the keyword that announces the list
         */
        private static boolean isSpanComma(Token token, Token lead) {
            return lead != null && token.value().equals(",") && token.owner() == lead.owner();
        }

        /**
         * The breaks of a type list that begins its line: after the keyword, in the compact form when the types fit on
         * one line one unit deeper, and also after each comma in the expanded form otherwise.
         *
         * @param line the line
         * @param lead the keyword that announces the list
         * @param terminator the file's line terminator
         * @param inner the indentation of the list's content, one unit deeper than the line
         */
        private List<Edit> spanEdits(Layout.Line line, Token lead, String terminator, String inner) {
            Token first = layout.next(lead);
            Token last = first;
            List<Token> commas = new ArrayList<>();
            for (Token token = first; ; token = layout.next(token)) {
                // Invariant: The declaration supplies a clause or body boundary. At EOF a partial list would need to
                // stop.
                assert token != null : "The type-list walk reaches a declaration boundary";
                if (
                    token.start() >= line.contentEnd()
                    || token.value().equals("{") || token.value().equals(";") || token != first && isSpanKeyword(token)
                ) {
                    break;
                }
                if (isSpanComma(token, lead)) {
                    commas.add(token);
                }
                last = token;
            }
            List<Edit> edits = new ArrayList<>();
            edits.add(new Edit(lead.end(), first.start(), terminator + inner));
            if (layout.width(inner) + (last.end() - first.start()) > layout.config().maxLineLength()) {
                for (Token comma : commas) {
                    int at = Lists.breakAfter(layout, comma, layout.next(comma));
                    if (at >= 0) {
                        edits.add(new Edit(at, layout.next(comma).start(), terminator + inner));
                    }
                }
            }
            return edits;
        }

        /**
         * The rightmost keyword on the line that announces a span of a declaration: implements, extends, permits,
         * throws.
         *
         * @param line the line
         */
        private Token spanKeyword(Layout.Line line) {
            Token found = null;
            for (
                Token token = line.first(); token != null && token.start() < line.contentEnd(); token = layout.next(
                    token
                )
            ) {
                if (token != line.first() && isSpanKeyword(token) && !commentBetween(layout.previous(token), token)) {
                    found = token;
                }
            }
            return found;
        }

        /**
         * The width of the widest line left by breaking every candidate of a line: after each candidate block's opening
         * marker, before its closing marker, after each comma of a list, after a declaration's annotations, before the
         * keywords that announce spans, around an expression that return or assignment parentheses can wrap, and before
         * operators. Each resulting line is indented one unit per open block, and the value of a key-value list one
         * unit more, as when its keys and values are on lines of their own; a line after an operator break is indented
         * by the continuation indentation. Compare widths with and without parentheses and operator breaks, including
         * operator breaks that keep the operand blocks intact.
         * With {@code codeOnly}, a comment that trails the line's code is not counted.
         *
         * @param line the line
         * @param codeOnly whether a comment that trails the code is left out, as floors require
         *
         * @return the width
         */
        int narrowest(Layout.Line line, boolean codeOnly) {
            Map<Layout.Line, Integer> widths = codeOnly ? narrowestCodeOnly : narrowestWithComments;
            Integer known = widths.get(line);
            if (known != null) {
                return known;
            }
            // Checking a continued block can measure later lines, which can have continued blocks of their own.
            int unwrapped = Math.min(widest(line, codeOnly, false, false, true), operatorFloor(line, codeOnly, false));
            int width = (
                wraps.containsKey(line.number())
                ? Math.min(
                    unwrapped, Math.min(widest(line, codeOnly, true, false, true), operatorFloor(line, codeOnly, true))
                )
                : unwrapped
            );
            widths.put(line, width);
            return width;
        }

        /**
         * Compares the width after operator breaks with operand blocks opened or kept intact.
         *
         * @param line the line to break
         * @param codeOnly whether to leave out a trailing comment
         * @param parentheses whether to count return or assignment parentheses
         *
         * @return the narrower width
         */
        private int operatorFloor(Layout.Line line, boolean codeOnly, boolean parentheses) {
            int width = widest(line, codeOnly, parentheses, true, true);
            if (!sameLineBlocks.containsKey(line.number()) && !continuedBlocks.containsKey(line.number())) {
                return width;
            }
            return Math.min(width, widest(line, codeOnly, parentheses, true, false));
        }

        /**
         * The width of the widest line left by a combination of candidate breaks. See {@link #narrowest}.
         *
         * @param line the line
         * @param codeOnly whether a comment that trails the code is left out, as floors require
         * @param parentheses whether parentheses around a return or assigned expression count
         * @param operatorBreaks whether breaks before operators count
         * @param blockBreaks whether to open existing blocks
         */
        private int widest(
            Layout.Line line, boolean codeOnly, boolean parentheses, boolean operatorBreaks, boolean blockBreaks
        ) {
            Set<Layout.Block> candidates = Collections.newSetFromMap(new IdentityHashMap<>());
            if (blockBreaks) {
                candidates.addAll(candidates(line, false));
            }
            WidthScan scan = new WidthScan(
                line, candidates, parentheses ? wraps.get(line.number()) : null, operatorBreaks
            );
            for (
                Token token = line.first(); token != null && token.start() < line.contentEnd(); token = layout.next(
                    token
                )
            ) {
                scan.visit(token);
            }
            // Invariant: floors supplies code-bearing lines. Otherwise a code-only calculation would have no last token
            // to use.
            assert !codeOnly || line.last() != null : "Code-only width requires a significant last token";
            int end = (
                codeOnly && line.last().end() <= line.contentEnd()
                ? line.last().end()
                : line.contentEnd()
            );
            return scan.finish(end);
        }

        /**
         * One pass of {@link #widest} over a line's tokens: it cuts the line into the segments that a combination of
         * candidate breaks leaves, indents each as its new line would be, and keeps the widest.
         *
         * <p>Each kind of break has its own step: before an operator, around the value that return or assignment
         * parentheses wrap, at a type list in a declaration, after a body's header, at a closing delimiter or a
         * declaration keyword, and after an opening delimiter, a list separator or a run of annotations.
         */
        private final class WidthScan {

            /**
             * The line being measured.
             */
            private final Layout.Line line;

            /**
             * The blocks this combination opens across lines.
             */
            private final Set<Layout.Block> candidates;

            /**
             * The return or assignment value these breaks wrap in parentheses, if any.
             */
            private final Parentheses.Site site;

            /**
             * Whether breaks before operators count.
             */
            private final boolean operatorBreaks;

            /**
             * Key-value lists whose current element is a value, which sits one level deeper than its key.
             */
            private final Set<Layout.Block> inValue = Collections.newSetFromMap(new IdentityHashMap<>());

            /**
             * Columns per indentation level.
             */
            private final int unit;

            /**
             * The line's own indentation, in columns.
             */
            private final int base;

            /**
             * The last token of the line's leading annotations, after which a declaration may break.
             */
            private final Token annotationEnd;

            /**
             * The body that opens on this line after its header, if any.
             */
            private final Body body;

            /**
             * The keyword that starts a type list in a declaration, such as {@code implements}, if any.
             */
            private final Token lead;

            /**
             * The continuation indentation of a break before an operator nested in a block.
             */
            private final int operatorContinuation;

            /**
             * The continuation indentation of a break before an operator at the line's own level.
             */
            private final int outerContinuation;

            /**
             * Additional indentation, by depth, that a break before an operator gives the rest of its level.
             */
            private final Map<Integer, Integer> extra = new HashMap<>();

            /**
             * How many opened blocks enclose the current segment.
             */
            private int depth;

            /**
             * The continuation indentation that a break at a declaration keyword gives every later segment.
             */
            private int continuation;

            /**
             * The widest segment so far, in columns.
             */
            private int widest;

            /**
             * Where the current segment starts.
             */
            private int segmentStart;

            /**
             * The width the closing parenthesis of a wrapped value adds to the last segment.
             */
            private int closer;

            /**
             * Starts a scan at the line's first token.
             *
             * @param line the line
             * @param candidates the blocks this combination opens
             * @param site the wrapped return or assigned value, or {@code null} when parentheses do not count
             * @param operatorBreaks whether breaks before operators count
             */
            WidthScan(
                Layout.Line line,
                Set<Layout.Block> candidates,
                Parentheses.Site site,
                boolean operatorBreaks
            ) {
                this.line = line;
                this.candidates = candidates;
                this.site = site;
                this.operatorBreaks = operatorBreaks;
                this.unit = layout.config().unitWidth();
                this.base = layout.width(line.indentation());
                this.segmentStart = line.first().start();
                this.annotationEnd = annotationRunEnd(line);
                this.body = bodies.get(line.number());
                this.lead = spanLead(line);
                this.operatorContinuation = layout.config().continuationUnits() * unit;
                this.outerContinuation = operatorBreaks ? continuationColumn(line) - base : 0;
            }

            /**
             * Applies every break that falls at one token, in the order they nest.
             *
             * @param token the token
             */
            void visit(Token token) {
                breakBeforeOperator(token);
                if (enterWrappedValue(token)) {
                    return;
                }
                leaveWrappedValue(token);
                if (breakAtTypeList(token) || enterBody(token)) {
                    return;
                }
                breakBeforeCloserOrKeyword(token);
                breakAfterOpenerOrSeparator(token);
            }

            /**
             * Ends the last segment at the line's end.
             *
             * @param end where the measured text ends
             *
             * @return the width of the widest segment
             */
            int finish(int end) {
                return Math.max(widest, width(indentation(), segmentStart, end) + closer);
            }

            /**
             * Breaks before an operator, unless the operator sits in a block that opens on this line and this
             * combination keeps closed. The rest of the operator's level is indented further.
             *
             * @param token the token
             */
            private void breakBeforeOperator(Token token) {
                if (!operatorBreaks || token == line.first() || !operators.containsKey(token)) {
                    return;
                }
                Layout.Block containing = structure.block(token);
                if (containing != null && containing.openLine() == line.number() && !candidates.contains(containing)) {
                    return;
                }
                endSegment(layout.previous(token).end(), 0);
                boolean inWrappedValue = site != null && depth == 1;
                extra.put(depth, depth == 0 ? outerContinuation : inWrappedValue ? 0 : operatorContinuation);
                segmentStart = token.start();
            }

            /**
             * Breaks after the token that the parentheses of a wrapped return or assigned value follow, and moves
             * the value to its own level.
             *
             * @param token the token
             *
             * @return whether the token was that anchor
             */
            private boolean enterWrappedValue(Token token) {
                if (site == null || token != site.anchor()) {
                    return false;
                }
                endSegment(token.end(), 2);
                depth++;
                extra.remove(depth);
                segmentStart = site.first().start();
                return true;
            }

            /**
             * Breaks before the terminator of a wrapped value, where its closing parenthesis goes.
             *
             * @param token the token
             */
            private void leaveWrappedValue(Token token) {
                if (site == null || token != site.terminator()) {
                    return;
                }
                endSegment(site.last().end(), 0);
                depth--;
                segmentStart = token.start();
                closer = 1;
            }

            /**
             * Breaks after the keyword that starts a declaration's type list, or after a comma in that list.
             *
             * @param token the token
             *
             * @return whether the token was such a keyword or comma
             */
            private boolean breakAtTypeList(Token token) {
                if (token != lead && !isSpanComma(token, lead)) {
                    return false;
                }
                endSegment(token.end(), 0);
                if (token == lead) {
                    depth++;
                }
                Token next = layout.next(token);
                // Invariant: A clause keyword or comma precedes a type or a later declaration boundary.
                // A truncated clause would need to stop at the last token end.
                assert next != null : "A type-list marker has a significant successor";
                segmentStart = next.start();
                return true;
            }

            /**
             * Breaks after the header of a body that opens on this line, and moves the body one level in.
             *
             * @param token the token
             *
             * @return whether the token ended that header
             */
            private boolean enterBody(Token token) {
                if (body == null || token != body.headerEnd()) {
                    return false;
                }
                endSegment(token.end(), 2);
                depth++;
                extra.remove(depth);
                segmentStart = body.first().start();
                return true;
            }

            /**
             * Breaks before the closing delimiter of an opened block, returning to its level, or before a keyword
             * that continues a declaration, which indents every later segment.
             *
             * @param token the token
             */
            private void breakBeforeCloserOrKeyword(Token token) {
                Layout.Block closed = layout.closed(token);
                boolean closes = closed != null && candidates.contains(closed);
                if (!closes && (token == line.first() || !isSpanKeyword(token))) {
                    return;
                }
                endSegment(layout.previous(token).end(), 0);
                if (closes) {
                    int levels = inValue.remove(closed) ? 2 : 1;
                    for (int k = 0; k < levels; k++) {
                        extra.remove(depth - k);
                    }
                    depth -= levels;
                } else {
                    continuation = layout.config().continuationUnits() * unit;
                }
                segmentStart = token.start();
            }

            /**
             * Breaks after the opening delimiter of an opened block, after a separator in an opened list, or after
             * the line's leading annotations. A key-value list moves each value one level deeper than its key.
             *
             * @param token the token
             */
            private void breakAfterOpenerOrSeparator(Token token) {
                Layout.Block opened = layout.opened(token);
                boolean opens = opened != null && candidates.contains(opened);
                Layout.Block list = token.value().equals(",") ? structure.block(token) : null;
                boolean separates = list != null && candidates.contains(list);
                if (!opens && !separates && token != annotationEnd) {
                    return;
                }
                endSegment(token.end(), 0);
                if (opens) {
                    depth++;
                    extra.remove(depth);
                }
                if (separates && keyCommas.contains(token)) {
                    inValue.add(list);
                    depth++;
                } else if (separates && inValue.remove(list)) {
                    depth--;
                }
                Token next = layout.next(token);
                // Invariant: A list opener or separator has its closer later, and declaration annotations
                // have a successor. A partial segment would stop at this token.
                assert next != null : "A segment delimiter has a following significant token";
                segmentStart = next.start();
            }

            /**
             * Ends the current segment and keeps its width when it is the widest.
             *
             * @param end where the segment ends
             * @param more columns the break adds after the segment, such as an opening parenthesis and a space
             */
            private void endSegment(int end, int more) {
                widest = Math.max(widest, width(indentation(), segmentStart, end) + more);
            }

            /**
             * The indentation of the current segment's line, in columns.
             *
             * @return the line's own indentation plus its continuation, its depth and its operator indentation
             */
            private int indentation() {
                return base + continuation + depth * unit + extra.getOrDefault(depth, 0);
            }
        }

        /**
         * The width of a range of text at an indentation, in columns.
         *
         * @param indentation the indentation in columns
         * @param start the range's start offset
         * @param end the range's end offset
         *
         * @return the width
         */
        private int width(int indentation, int start, int end) {
            if (end <= start) {
                return 0;
            }
            return indentation + layout.text().substring(start, end).strip().length();
        }

        /**
         * Whether a comment lies between two tokens.
         *
         * @param from the token before
         * @param to the token after
         *
         * @return whether one does
         */
        private boolean commentBetween(Token from, Token to) {
            for (int k = from.index() + 1; k < to.index(); k++) {
                if (layout.model().tokens().get(k).kind().isComment()) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * An indivisible comment unit wider than the limit exempts its line.
     *
     * @param floor the comment line's indentation, leader and longest unit that cannot be broken
     * @param limit the maximum line length
     *
     * @return whether the rule applies to the comment line at that limit
     */
    public static boolean commentSubjectToLimit(int floor, int limit) {
        return floor <= limit;
    }

    /**
     * The line-length exemptions independent of the configured limit.
     *
     * @param layout the file's layout
     * @param line the line to classify
     *
     * @return why the line is outside the rule at every limit, or {@code null} when it is not exempt
     */
    public static String fixedExemption(Layout layout, Layout.Line line) {
        if (isPackageOrImport(line)) {
            return "package or import declaration";
        }
        if (line.insideToken()) {
            Token token = layout.model().tokenAt(line.start());
            if (token.isTextBlock()) {
                return "inside a Java text block";
            }
        }
        return null;
    }

    /**
     * Whether a line holds a {@code package} or {@code import} declaration. Such a line is exempt from the maximum line
     * length: it cannot be broken, and it is read by tools more than by people.
     *
     * @param line a line
     *
     * @return whether it is exempt
     */
    public static boolean isPackageOrImport(Layout.Line line) {
        Token first = line.first();
        return (
            first != null && !line.insideToken() && first.role() == Role.KEYWORD
            && (first.value().equals("package") || first.value().equals("import"))
        );
    }

    /**
     * Whether a token is a keyword that announces the type list of a declaration: {@code implements}, {@code extends},
     * {@code permits}, or {@code throws}.
     *
     * @param token a token
     *
     * @return whether it announces a type list
     */
    static boolean isSpanKeyword(Token token) {
        return token.role() == Role.KEYWORD && SPAN_KEYWORDS.contains(token.value()) && isDeclaration(
            token.owner().kind()
        );
    }

    /**
     * Whether a kind of element is a declaration that a type list can belong to.
     *
     * @param kind the kind
     *
     * @return whether it is
     */
    private static boolean isDeclaration(Tree.Kind kind) {
        return (
            kind == Tree.Kind.CLASS || kind == Tree.Kind.INTERFACE || kind == Tree.Kind.ENUM || kind == Tree.Kind.RECORD
            || kind == Tree.Kind.METHOD
        );
    }

    /**
     * Whether a token ends an annotation among a declaration's modifiers.
     *
     * @param token the token
     */
    private static boolean endsDeclarationAnnotation(Token token) {
        for (Element up = token.owner(); up != null; up = up.parent()) {
            if (up.kind() == Tree.Kind.ANNOTATION) {
                return up.end() == token.end() && up.parent().kind() == Tree.Kind.MODIFIERS;
            }
        }
        return false;
    }

    /**
     * Whether a token begins an annotation.
     *
     * @param token a token
     *
     * @return whether it does
     */
    private static boolean startsAnnotation(Token token) {
        return token.value().equals("@") && token.owner().kind() == Tree.Kind.ANNOTATION;
    }
}
