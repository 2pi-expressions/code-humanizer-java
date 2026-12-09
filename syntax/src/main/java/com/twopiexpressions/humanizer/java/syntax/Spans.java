// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.CompoundAssignmentTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TryTree;
import com.sun.source.tree.UnaryTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the elements of a parse: javac's trees that have text, nested by containment of their spans. It then lexes
 * every gap, so that the gaps and the literals cover the text exactly once.
 */
final class Spans {

    /**
     * The elements and tokens of a text.
     *
     * @param root the compilation unit's element, spanning the whole text
     * @param elements every element, by its tree
     * @param tokens every token, in text order
     */
    record Built(Element root, Map<Tree, Element> elements, List<Token> tokens) {
    }

    /**
     * Not instantiable: static members only.
     */
    private Spans() {
        // Static methods only.
    }

    /**
     * Builds the elements and tokens.
     *
     * @param text the file's text
     * @param unit javac's tree
     * @param positions javac's positions
     *
     * @return the elements, nested, and the tokens
     *
     * @throws LayerDefect when spans overlap without nesting, or a gap holds something the gap lexer does not know
     */
    static Built build(String text, CompilationUnitTree unit, SourcePositions positions) {
        Element root = new Element(unit, 0, text.length(), -1);
        Map<Tree, Element> elements = new IdentityHashMap<>();
        elements.put(unit, root);
        List<Element> spans = collect(text, unit, positions);

        for (Element element : spans) {
            elements.put(element.tree(), element);
        }
        for (Element element : elements.values()) {
            element.index(elements);
        }
        nest(root, spans);
        List<Token> tokens = tokens(text, root, spans);
        return new Built(root, elements, tokens);
    }

    /**
     * Every tree with a non-empty span, in scan order. A tree reached twice is counted once.
     *
     * @param text the file's text
     * @param unit javac's tree
     * @param positions javac's positions
     *
     * @return the elements, unnested
     */
    private static List<Element> collect(String text, CompilationUnitTree unit, SourcePositions positions) {
        List<Element> spans = new ArrayList<>();
        Set<Tree> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Map<Tree, Long> starts = laterVariableArrayTypes(unit, positions);

        new TreeScanner<Void, Void>() {
            @Override
            public Void visitMethod(MethodTree method, Void unused) {
                // Compact constructors borrow their parameters from the record header. Their copies have no end
                // position, but their modifier trees can have the same positions as the header's modifiers.
                for (VariableTree parameter : method.getParameters()) {
                    if (positions.getEndPosition(unit, parameter) < 0) {
                        seen.add(parameter);
                    }
                }
                return super.visitMethod(method, unused);
            }

            @Override
            public Void visitTry(TryTree statement, Void unused) {
                for (Tree resource : statement.getResources()) {
                    if (
                        resource instanceof VariableTree variable
                        && hasImplicitResourceModifiers(text, unit, positions, variable)
                    ) {
                        seen.add(variable.getModifiers());
                    }
                }
                return super.visitTry(statement, unused);
            }

            @Override
            public Void scan(Tree tree, Void unused) {
                if (tree == null || !seen.add(tree)) {
                    return null;
                }
                if (tree != unit) {
                    long start = starts.getOrDefault(tree, positions.getStartPosition(unit, tree));
                    long end = positions.getEndPosition(unit, tree);
                    if (hasSourceSpan(text, start, end)) {
                        spans.add(new Element(tree, (int) start, (int) end, spans.size()));
                    }
                }
                return super.scan(tree, unused);
            }
        }.scan(unit, null);
        return spans;
    }

    /**
     * javac 17–19 can give the implicit final modifier of a resource the span of its written type or
     * {@code var}. The declaration owns that text. Written modifiers and annotations keep their own trees.
     *
     * @param text the file's text
     * @param unit the compilation unit
     * @param positions javac's source positions
     * @param variable the resource declaration
     *
     * @return whether the modifiers tree borrows the source text of the type
     */
    private static boolean hasImplicitResourceModifiers(
        String text, CompilationUnitTree unit, SourcePositions positions, VariableTree variable
    ) {
        ModifiersTree modifiers = variable.getModifiers();
        long start = positions.getStartPosition(unit, modifiers);
        long end = positions.getEndPosition(unit, modifiers);
        if (!modifiers.getAnnotations().isEmpty() || !hasSourceSpan(text, start, end)) {
            return false;
        }
        Tree type = variable.getType();
        if (type != null) {
            return start == positions.getStartPosition(unit, type);
        }
        return (
            GapLexer.lex(text, (int) start, (int) end, false).stream()
            .map(Token::value).toList().equals(List.of("var"))
        );
    }

    /**
     * Checks whether javac provided a nonempty span within the source.
     *
     * @param text the original source
     * @param start the start offset
     * @param end the exclusive end offset
     *
     * @return whether the span can be used
     */
    private static boolean hasSourceSpan(String text, long start, long end) {
        return start >= 0 && end > start && end <= text.length();
    }

    /**
     * The quirk "brackets after a later variable's name", when the declaration has modifiers or annotations. In
     * {@code private int a, b[];}, javac starts the array type of {@code b} at the shared type {@code int}, inside the
     * span of {@code a}, which starts at {@code private}. The two spans would overlap without nesting. The array type,
     * and each array type around the shared type, is taken to start where the declaration's first variable starts, so
     * that it contains the earlier variables, as it already does when the declaration has no modifiers.
     *
     * @param unit javac's tree
     * @param positions javac's positions
     *
     * @return the start each widened array type gets, by tree
     */
    private static Map<Tree, Long> laterVariableArrayTypes(CompilationUnitTree unit, SourcePositions positions) {
        Map<Tree, Long> starts = new IdentityHashMap<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitBlock(BlockTree block, Void unused) {
                group(block.getStatements());
                return super.visitBlock(block, unused);
            }

            @Override
            public Void visitClass(ClassTree type, Void unused) {
                group(type.getMembers());
                return super.visitClass(type, unused);
            }

            @Override
            public Void visitForLoop(ForLoopTree loop, Void unused) {
                group(loop.getInitializer());
                return super.visitForLoop(loop, unused);
            }

            @Override
            public Void visitCase(CaseTree kase, Void unused) {
                if (kase.getStatements() != null) {
                    group(kase.getStatements());
                }
                return super.visitCase(kase, unused);
            }

            private void group(List<? extends Tree> trees) {
                VariableTree first = null;
                Set<Tree> earlierTypes = Collections.newSetFromMap(new IdentityHashMap<>());
                for (int i = 0; i < trees.size(); i++) {
                    if (!(trees.get(i) instanceof VariableTree variable)) {
                        first = null;
                        continue;
                    }
                    if (first == null || first.getModifiers() != variable.getModifiers()) {
                        first = variable;
                        earlierTypes.clear();
                        for (Tree type = variable.getType(); type != null; type = arrayComponent(type)) {
                            earlierTypes.add(type);
                        }
                        continue;
                    }
                    long groupStart = positions.getStartPosition(unit, first);
                    for (Tree type = variable.getType();;) {
                        // Defensive decision: A different compiler could omit the type of a later declarator.
                        if (type == null) {
                            // Unreachable defensive path: javac rejects typeless declarators before span building.
                            break;
                        }
                        if (!earlierTypes.add(type)) {
                            break;
                        }
                        Tree component = arrayComponent(type);
                        // Defensive decision: A distinct base from a different compiler must stay at its own position.
                        if (component == null) {
                            // Unreachable defensive path: javac reuses the base tree recorded for the first declarator.
                            break;
                        }
                        if (positions.getStartPosition(unit, type) > groupStart) {
                            starts.put(type, groupStart);
                        }
                        type = component;
                    }
                }
            }
        }.scan(unit, null);
        return starts;
    }

    /**
     * The next node of an array type, including javac's wrapper for annotations on a dimension.
     * Returns {@code null} at the end of the array chain.
     *
     * @param type the current type
     */
    private static Tree arrayComponent(Tree type) {
        if (type instanceof ArrayTypeTree array) {
            return array.getType();
        }
        if (type instanceof AnnotatedTypeTree annotated && annotated.getUnderlyingType() instanceof ArrayTypeTree) {
            return annotated.getUnderlyingType();
        }
        return null;
    }

    /**
     * Nests the spans by containment: a span's parent is the smallest span that contains it.
     *
     * @param root the file's element
     * @param spans the other elements, in scan order
     *
     * @throws LayerDefect when a span overlaps another without either containing the other
     */
    static void nest(Element root, List<Element> spans) {
        List<Element> sorted = new ArrayList<>(spans);
        sorted.sort(
            Comparator.comparingInt(Element::start)
            .thenComparing(Comparator.comparingInt(Element::end).reversed())
            .thenComparingInt(Element::order)
        );
        Deque<Element> open = new ArrayDeque<>();
        open.push(root);

        for (Element element : sorted) {
            while (open.peek() != root && open.peek().end() <= element.start()) {
                open.pop();
            }
            Element parent = open.peek();
            if (element.end() > parent.end()) {
                throw new LayerDefect(
                    "spans nest",
                    element.start(),
                    element.kind() + " " + span(element) + " overlaps " + parent.kind() + " " + span(parent)
                );
            }
            element.parent(parent);
            parent.mutableChildren().add(element);
            open.push(element);
        }
    }

    /**
     * Lexes every gap and every literal, and checks that their tokens cover the text exactly once.
     *
     * @param text the file's text
     * @param root the file's element
     * @param spans the other elements
     *
     * @return the tokens, in order
     */
    private static List<Token> tokens(String text, Element root, List<Element> spans) {
        List<Element> all = new ArrayList<>(spans.size() + 1);
        all.add(root);
        all.addAll(spans);
        List<Token> tokens = new ArrayList<>();

        for (Element element : all) {
            if (element.tree() instanceof LiteralTree) {
                literal(text, element, tokens);
                continue;
            }
            boolean operatorGap = isOperator(element.tree());
            int cursor = element.start();
            for (Element child : element.children()) {
                gap(text, element, cursor, child.start(), operatorGap, tokens);
                cursor = child.end();
            }
            gap(text, element, cursor, element.end(), operatorGap, tokens);
        }
        tokens.sort(Comparator.comparingInt(Token::start));
        checkCoverage(tokens, text.length());
        return tokens;
    }

    /**
     * Self-check 5: the tokens, in order, cover the text exactly once. Numbers the tokens.
     *
     * @param tokens the tokens, in order
     * @param length the text's length
     *
     * @throws LayerDefect when a token overlaps the one before it, leaves a hole, or the tokens end early
     */
    static void checkCoverage(List<Token> tokens, int length) {
        int expected = 0;

        for (int i = 0; i < tokens.size(); i++) {
            Token token = tokens.get(i);
            if (token.start() != expected) {
                throw new LayerDefect(
                    "rebuild", Math.min(token.start(), expected), "the tokens do not cover the text exactly"
                );
            }
            token.index(i);
            expected = token.end();
        }
        if (expected != length) {
            throw new LayerDefect("rebuild", expected, "the tokens end before the text does");
        }
    }

    /**
     * Lexes one gap and adds its tokens, owned by the element whose gap it is.
     *
     * @param text the file's text
     * @param owner the element
     * @param start where the gap starts
     * @param end the offset after it
     * @param operatorGap whether the gap holds a binary operator, where {@code >>} is one token
     * @param tokens the tokens to add to
     */
    private static void gap(String text, Element owner, int start, int end, boolean operatorGap, List<Token> tokens) {
        if (start >= end) {
            return;
        }
        for (Token token : GapLexer.lex(text, start, end, operatorGap)) {
            token.owner(owner);
            owner.gapTokens().add(token);
            tokens.add(token);
        }
    }

    /**
     * A literal is one token. When javac folds a minus into a decimal integer literal, the sign and any trivia
     * after it get their own tokens. Locate them in translated text and keep their original spellings and offsets.
     *
     * @param text the file's text
     * @param element the literal's element
     * @param tokens the tokens to add to
     */
    private static void literal(String text, Element element, List<Token> tokens) {
        int start = element.start();
        int end = element.end();

        if (text.charAt(start) == '-' || text.charAt(start) == '\\') {
            GapLexer.Translation source = GapLexer.Translation.of(text, start, end);
            String chars = source.chars();
            if (chars.startsWith("-")) {
                int signEnd = source.raw(1);
                Token minus = new Token(TokenKind.OPERATOR, start, signEnd, text.substring(start, signEnd), "-");
                minus.owner(element);
                minus.role(Role.OPERATOR);
                tokens.add(minus);

                int number = chars.length();
                char last = chars.charAt(number - 1);
                if (last == 'l' || last == 'L') {
                    number--;
                }
                while (number > 1 && isDecimalDigitOrSeparator(chars.charAt(number - 1))) {
                    number--;
                }
                int numberStart = source.raw(number);
                gap(text, element, signEnd, numberStart, false, tokens);
                start = numberStart;
            }
        }
        String literal = text.substring(start, end);
        Token token = new Token(TokenKind.LITERAL, start, end, literal, literal);
        token.owner(element);
        token.role(Role.LITERAL);
        tokens.add(token);
    }

    /**
     * Whether a character can occur among the digits of a decimal integer literal.
     *
     * @param c the character
     *
     * @return whether it can
     */
    private static boolean isDecimalDigitOrSeparator(char c) {
        return c >= '0' && c <= '9' || c == '_';
    }

    /**
     * Whether a tree is a unary, binary, or compound assignment operator, whose gaps hold operator tokens.
     *
     * @param tree the tree
     *
     * @return whether it is an operator
     */
    private static boolean isOperator(Tree tree) {
        return (
            tree instanceof BinaryTree || tree instanceof UnaryTree || tree instanceof CompoundAssignmentTree
            || tree instanceof AssignmentTree
        );
    }

    /**
     * Describes an element for a decline: its kind and its offsets.
     *
     * @param element the element
     *
     * @return the description
     */
    private static String span(Element element) {
        return "[" + element.start() + "," + element.end() + ")";
    }
}
