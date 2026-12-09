// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.source.TextLine;
import java.util.ArrayList;
import java.util.List;

/**
 * Rewrites each line's leading whitespace to the same visual column, using tabs where possible with tab stops of 4.
 * Lines inside text blocks are left alone; lines inside block comments are rewritten.
 */
public final class Retab implements Transformer {

    /**
     * The tab width the rewritten indentation assumes.
     */
    private static final int TAB_WIDTH = 4;

    @Override
    public String id() {
        return "retab";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return Prepared.of(unit).map(prepared -> prepared.result(rewrite(prepared))).orElseGet(
            () -> TransformResult.unsupported(unit.bytes())
        );
    }

    /**
     * Rewrites each line's indentation to the same width with tabs where possible.
     *
     * @param prepared the parsed file
     *
     * @return the new text
     */
    private static String rewrite(Prepared prepared) {
        String text = prepared.text();
        List<TextEdit> edits = new ArrayList<>();

        for (TextLine line : TextLine.split(text)) {
            if (prepared.lexed().insideTextBlock(line.start())) {
                continue;
            }
            int end = line.start();
            int column = 0;

            while (end < line.contentEnd() && (text.charAt(end) == ' ' || text.charAt(end) == '\t')) {
                column = text.charAt(end) == '\t' ? (column / TAB_WIDTH + 1) * TAB_WIDTH : column + 1;
                end++;
            }
            String indentation = "\t".repeat(column / TAB_WIDTH) + " ".repeat(column % TAB_WIDTH);

            if (!indentation.equals(text.substring(line.start(), end))) {
                edits.add(new TextEdit(line.start(), end, indentation));
            }
        }
        return TextEdit.apply(text, edits);
    }
}
