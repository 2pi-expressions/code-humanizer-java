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
 * Moves each end-of-line {@code //} comment onto its own line above its code line, with that line's indentation
 * and line ending. Lines that start inside a block comment or text block are skipped.
 */
public final class MoveEolComments implements Transformer {

    @Override
    public String id() {
        return "move-eol-comments";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return Prepared.of(unit).map(prepared -> prepared.result(rewrite(prepared))).orElseGet(
            () -> TransformResult.unsupported(unit.bytes())
        );
    }

    /**
     * Moves each end-of-line comment to a line of its own before its line.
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
            int index = TextLine.indexAt(lines, comment.start());
            TextLine line = lines.get(index);
            boolean continued = prepared.lexed().insideBlockComment(line.start()) || prepared.lexed().insideTextBlock(
                line.start()
            );

            if (continued || text.substring(line.start(), comment.start()).isBlank()) {
                continue;
            }
            String terminator = terminator(text, lines, index);

            if (terminator.isEmpty()) {
                continue;
            }
            int indentationEnd = line.start();

            // Code precedes the comment on its line, checked above, so both scans stop at that code.
            while (Character.isWhitespace(text.charAt(indentationEnd))) {
                indentationEnd++;
            }
            int codeEnd = comment.start();

            while (text.charAt(codeEnd - 1) == ' ' || text.charAt(codeEnd - 1) == '\t') {
                codeEnd--;
            }
            // Invariant: Neither scan can pass the code between the line's start and the comment. Otherwise the moved
            // comment would take code with it.
            assert indentationEnd < codeEnd : "Code lies between the indentation and the comment";
            String moved = text.substring(line.start(), indentationEnd) + text.substring(
                comment.start(), comment.end()
            ) + terminator;
            edits.add(new TextEdit(line.start(), line.start(), moved));
            edits.add(new TextEdit(codeEnd, comment.end(), ""));
        }
        return TextEdit.apply(text, edits);
    }

    /**
     * The line terminator of a line, or the file's first one for a last line without one.
     *
     * @param text the text
     * @param lines its lines
     * @param index the line's index
     *
     * @return the terminator
     */
    private static String terminator(String text, List<TextLine> lines, int index) {
        String own = lines.get(index).terminator(text);
        return own.isEmpty() && index > 0 ? lines.get(index - 1).terminator(text) : own;
    }
}
