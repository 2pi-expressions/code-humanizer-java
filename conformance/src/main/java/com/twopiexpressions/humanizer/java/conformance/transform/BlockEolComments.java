// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.source.Comment;
import com.twopiexpressions.humanizer.java.conformance.source.TextLine;
import java.util.ArrayList;
import java.util.List;

/**
 * Rewrites each end-of-line {@code //} comment, other than {@code ///}, as a traditional comment, unless its text
 * contains a comment end or a Unicode escape.
 */
public final class BlockEolComments implements Transformer {

    @Override
    public String id() {
        return "block-eol-comments";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return Prepared.of(unit).map(prepared -> prepared.result(rewrite(prepared))).orElseGet(
            () -> TransformResult.unsupported(unit.bytes())
        );
    }

    /**
     * Turns each end-of-line comment into a block comment.
     *
     * @param prepared the parsed file
     *
     * @return the new text
     */
    private static String rewrite(Prepared prepared) {
        String text = prepared.text();
        List<TextLine> lines = TextLine.split(text);
        List<TextEdit> edits = new ArrayList<>();

        for (Comment comment : prepared.lexed().comments()) {
            if (comment.kind() != Comment.Kind.LINE) {
                continue;
            }
            TextLine line = lines.get(TextLine.indexAt(lines, comment.start()));
            String raw = text.substring(comment.start(), comment.end());

            if (text.substring(line.start(), comment.start()).isBlank() || raw.contains("*/") || raw.contains("\\u")) {
                continue;
            }
            String content = raw.substring(2);
            String opening = content.startsWith(" ") ? "/*" : "/* ";
            edits.add(new TextEdit(comment.start(), comment.end(), opening + content + " */"));
        }
        return TextEdit.apply(text, edits);
    }
}
