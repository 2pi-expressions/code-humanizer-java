// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.DocTrees;
import java.util.List;

/**
 * The result of parsing a text with javac.
 *
 * @param text the parsed text
 * @param unit the parse tree, or {@code null} if javac crashed
 * @param trees javac's tree utilities for the parse, or {@code null} if javac crashed
 * @param errors the error diagnostics as {@code line:column message}
 */
public record ParsedSource(String text, CompilationUnitTree unit, DocTrees trees, List<String> errors) {

    /**
     * Copies the error list.
     */
    public ParsedSource {
        errors = List.copyOf(errors);
    }

    /**
     * Whether javac parsed the text without errors.
     */
    public boolean parsed() {
        return errors.isEmpty() && unit != null;
    }

    /**
     * A tree's start offset, or -1 when unknown.
     *
     * @param tree the tree
     */
    public long start(Tree tree) {
        return trees.getSourcePositions().getStartPosition(unit, tree);
    }

    /**
     * A tree's end offset, or -1 when unknown.
     *
     * @param tree the tree
     */
    public long end(Tree tree) {
        return trees.getSourcePositions().getEndPosition(unit, tree);
    }
}
