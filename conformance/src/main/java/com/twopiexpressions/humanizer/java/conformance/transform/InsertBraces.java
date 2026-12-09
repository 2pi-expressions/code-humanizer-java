// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Wraps each single-statement body of {@code if}, {@code else}, {@code for}, {@code while}, and {@code do} in braces
 * at the positions javac reports, except an {@code if} that directly follows {@code else}.
 */
public final class InsertBraces implements Transformer {

    @Override
    public String id() {
        return "insert-braces";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return Prepared.of(unit).map(prepared -> prepared.result(rewrite(prepared))).orElseGet(
            () -> TransformResult.unsupported(unit.bytes())
        );
    }

    /**
     * Braces each single-statement body at javac's positions.
     *
     * @param prepared the parsed file
     *
     * @return the new text
     */
    private static String rewrite(Prepared prepared) {
        List<TextEdit> edits = new ArrayList<>();

        new TreeScanner<Void, Void>() {
            @Override
            public Void visitIf(IfTree node, Void unused) {
                brace(node.getThenStatement());

                if (node.getElseStatement() != null && node.getElseStatement().getKind() != Tree.Kind.IF) {
                    brace(node.getElseStatement());
                }
                return super.visitIf(node, unused);
            }

            @Override
            public Void visitForLoop(ForLoopTree node, Void unused) {
                brace(node.getStatement());
                return super.visitForLoop(node, unused);
            }

            @Override
            public Void visitEnhancedForLoop(EnhancedForLoopTree node, Void unused) {
                brace(node.getStatement());
                return super.visitEnhancedForLoop(node, unused);
            }

            @Override
            public Void visitWhileLoop(WhileLoopTree node, Void unused) {
                brace(node.getStatement());
                return super.visitWhileLoop(node, unused);
            }

            @Override
            public Void visitDoWhileLoop(DoWhileLoopTree node, Void unused) {
                brace(node.getStatement());
                return super.visitDoWhileLoop(node, unused);
            }

            private void brace(StatementTree body) {
                // Invariant: visitIf passes an else body only when there is one, and javac gives every loop and then
                // branch a statement. A missing body would have nothing to brace.
                assert body != null : "Every visited body is present";
                if (body.getKind() == Tree.Kind.BLOCK) {
                    return;
                }
                long start = prepared.parsed().start(body);
                long end = prepared.parsed().end(body);
                // Invariant: Prepared accepts only a file javac parsed without errors, and javac records the range of
                // every statement it reads. Without one the braces could not be placed.
                assert start >= 0 && end > start : "javac positions every parsed statement";
                edits.add(new TextEdit((int) start, (int) start, "{ "));
                edits.add(new TextEdit((int) end, (int) end, " }"));
            }
        }.scan(prepared.parsed().unit(), null);
        return TextEdit.apply(prepared.text(), edits);
    }
}
