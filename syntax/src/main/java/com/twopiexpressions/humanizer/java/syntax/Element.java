// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import com.sun.source.tree.Tree;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * One of javac's trees that has text, with its span. Elements nest by containment of their spans, which differs from
 * javac's parent and child links where javac positions a construct unusually.
 */
public final class Element {

    private final Tree tree;
    private final int start;
    private final int end;
    private final int order;
    private Element parent;
    private final List<Element> children = new ArrayList<>();
    private final List<Token> gapTokens = new ArrayList<>();
    private final List<Token> tokens = new ArrayList<>();
    private boolean nameClaimed;
    private Map<Tree, Element> index = Map.of();

    /**
     * Creates an element for a tree's span; the builder nests it and gives it its tokens afterwards.
     *
     * @param tree the javac tree
     * @param start the offset where the span starts
     * @param end the offset after the span
     * @param order the tree's position in javac's scan order, which breaks ties between equal spans
     */
    Element(Tree tree, int start, int end, int order) {
        this.tree = tree;
        this.start = start;
        this.end = end;
        this.order = order;
    }

    /**
     * javac's tree.
     *
     * @return the tree
     */
    public Tree tree() {
        return tree;
    }

    /**
     * The tree's kind.
     *
     * @return the kind
     */
    public Tree.Kind kind() {
        return tree.getKind();
    }

    /**
     * The offset where javac's span of the tree starts.
     *
     * @return the start offset
     */
    public int start() {
        return start;
    }

    /**
     * The offset where javac's span of the tree ends.
     *
     * @return the end offset
     */
    public int end() {
        return end;
    }

    /**
     * The smallest element whose span contains this one, or {@code null} for the compilation unit.
     *
     * @return the parent
     */
    public Element parent() {
        return parent;
    }

    /**
     * The elements whose spans this one contains directly, in text order.
     *
     * @return the children
     */
    public List<Element> children() {
        return Collections.unmodifiableList(children);
    }

    /**
     * The tokens this element owns, in text order: the significant tokens the grammar gives it, and the trivia in its
     * gaps.
     *
     * @return the tokens
     */
    public List<Token> tokens() {
        return Collections.unmodifiableList(tokens);
    }

    /**
     * The tree's position in javac's scan order, which orders elements whose spans are equal.
     *
     * @return the position
     */
    int order() {
        return order;
    }

    /**
     * Sets the parent while the builder nests the spans.
     *
     * @param newParent the smallest element that contains this one
     */
    void parent(Element newParent) {
        parent = newParent;
    }

    /**
     * The children, for the builder to add to while it nests the spans; read them through {@code children()}.
     *
     * @return the mutable list
     */
    List<Element> mutableChildren() {
        return children;
    }

    /**
     * The tokens lexed in this element's gaps, before any quirk moves one to another element.
     */
    List<Token> gapTokens() {
        return gapTokens;
    }

    /**
     * The tokens of this element's gaps, for the builder and the gap parser to fill.
     *
     * @return the mutable list
     */
    List<Token> mutableTokens() {
        return tokens;
    }

    /**
     * The element of another tree of the same file, or {@code null} when that tree has no text.
     *
     * @param other a tree of the same compilation unit, such as one a grammar names
     *
     * @return its element, or {@code null} when it has no span of its own
     */
    Element find(Tree other) {
        return other == null ? null : index.get(other);
    }

    /**
     * Gives the element the index of every element of the file, so that {@link #find} answers in constant time.
     *
     * @param newIndex the elements by tree
     */
    void index(Map<Tree, Element> newIndex) {
        index = newIndex;
    }

    /**
     * Whether a name in this element's gaps has already been given to it. javac records some names without a position,
     * and the gap parser gives each such name to one element only.
     *
     * @return whether the name is claimed
     */
    boolean nameClaimed() {
        return nameClaimed;
    }

    /**
     * Records that this element's name has been found in its gaps, so that no other token is taken for it.
     */
    void claimName() {
        nameClaimed = true;
    }

    @Override
    public String toString() {
        return tree.getKind() + "[" + start + "," + end + ")";
    }
}
