// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.Tree;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Parses every element's gaps with the grammar of its kind, children first, so that a quirk in a child can give a
 * token to its parent before the parent's grammar runs. Every significant token ends up with an owner and a role.
 */
final class GapParser {

    /**
     * Not instantiable: static members only.
     */
    private GapParser() {
        // Static methods only.
    }

    /**
     * Parses the gaps of all elements.
     *
     * @param built the elements and tokens
     * @param quirkUses where to count the quirk alternatives used
     *
     * @throws LayerDefect when an element's gaps match neither its grammar nor one of its quirks
     */
    static void parse(Spans.Built built, Map<String, Integer> quirkUses) {
        for (Element element : childrenFirst(built.root())) {
            if (element.tree() instanceof LiteralTree) {
                continue;
            }
            Pattern grammar = Grammars.of(element.kind());
            List<Object> items = items(element);
            if (grammar == null) {
                throw new LayerDefect("gap grammar", element.start(), "no grammar for " + element.kind());
            }
            Pattern.Match match = new Pattern.Match(element, items, built.elements());
            if (grammar.match(match, 0) != items.size()) {
                throw new LayerDefect("gap grammar", element.start(), element.kind() + " " + describe(items));
            }
            match.apply(quirkUses);
        }
        for (Token token : built.tokens()) {
            if (!token.isTrivia() && token.role() == null) {
                throw new LayerDefect(
                    "gap grammar", token.start(), "no role for '" + token.text() + "' in " + token.owner().kind()
                );
            }
            token.owner().mutableTokens().add(token);
        }
    }

    /**
     * Every element, each after all the elements it contains.
     *
     * @param root the file's root element
     *
     * @return the elements, children before their parents
     */
    private static List<Element> childrenFirst(Element root) {
        List<Element> preorder = new ArrayList<>();
        Deque<Element> stack = new ArrayDeque<>();
        stack.push(root);
        while (!stack.isEmpty()) {
            Element element = stack.pop();
            preorder.add(element);
            for (Element child : element.children()) {
                stack.push(child);
            }
        }
        List<Element> result = new ArrayList<>(preorder.size());
        for (int i = preorder.size() - 1; i >= 0; i--) {
            result.add(preorder.get(i));
        }
        return result;
    }

    /**
     * An element's significant gap tokens and its children, in text order.
     *
     * @param element an element
     *
     * @return its significant tokens and child elements, interleaved in source order
     */
    private static List<Object> items(Element element) {
        List<Object> items = new ArrayList<>();
        List<Element> children = element.children();
        int next = 0;
        for (Token token : element.gapTokens()) {
            if (token.isTrivia()) {
                continue;
            }
            while (next < children.size() && children.get(next).start() < token.start()) {
                items.add(children.get(next++));
            }
            items.add(token);
        }
        while (next < children.size()) {
            items.add(children.get(next++));
        }
        return items;
    }

    /**
     * Describes items for a decline: each token's text and each child's kind, so that the reason names what did not
     * match.
     *
     * @param items the items that no grammar consumed
     *
     * @return the description
     */
    private static String describe(List<Object> items) {
        StringJoiner joiner = new StringJoiner(" ", "[", "]");
        for (Object item : items) {
            joiner.add(item instanceof Token ? "'" + ((Token) item).value() + "'" : kind((Element) item));
            if (joiner.length() > 200) {
                joiner.add("...");
                break;
            }
        }
        return joiner.toString();
    }

    /**
     * The name of an element's kind as the grammars know it, which tells apart the kinds javac shares among trees.
     *
     * @param element an element
     *
     * @return the grammar's name for its kind
     */
    private static String kind(Element element) {
        Tree.Kind kind = element.kind();
        return kind.name();
    }
}
