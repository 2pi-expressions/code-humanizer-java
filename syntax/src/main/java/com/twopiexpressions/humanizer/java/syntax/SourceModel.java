// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.DocTrees;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * A file read by the gap layer: its text, javac's tree, the elements nested by their spans, and every token with its
 * owner and role. It changes only through edits, which give a new model.
 */
public final class SourceModel {

    private final SourceText source;
    private final ReadOptions options;
    private final JavacReader.Parsed parsed;
    private final Spans.Built built;
    private final Map<String, Integer> quirkUses;
    private final int[] lineStarts;

    /**
     * Creates the model of a read file; {@link Syntax#read} builds it after every self-check passed.
     *
     * @param source the decoded text
     * @param options how the file was read
     * @param parsed javac's parse
     * @param built the elements and tokens
     * @param quirkUses how often each quirk was used
     */
    SourceModel(
        SourceText source,
        ReadOptions options,
        JavacReader.Parsed parsed,
        Spans.Built built,
        Map<String, Integer> quirkUses
    ) {
        this.source = source;
        this.options = options;
        this.parsed = parsed;
        this.built = built;
        this.quirkUses = Collections.unmodifiableMap(quirkUses);
        this.lineStarts = lineStarts(source.text());
    }

    /**
     * The text, without a byte order mark.
     *
     * @return the text
     */
    public String text() {
        return source.text();
    }

    /**
     * The decoded source, with its charset and byte order mark.
     *
     * @return the source
     */
    public SourceText source() {
        return source;
    }

    /**
     * javac's compilation unit.
     *
     * @return the tree
     */
    public CompilationUnitTree unit() {
        return parsed.unit();
    }

    /**
     * Javac's documentation trees and source positions for this compilation unit.
     *
     * @return the documentation tree service
     */
    public DocTrees docTrees() {
        return parsed.docs();
    }

    /**
     * The source level the file was parsed at.
     *
     * @return the level
     */
    public int sourceLevel() {
        return parsed.level();
    }

    /**
     * Every token, trivia included, in text order. Together they rebuild the text exactly.
     *
     * @return the tokens
     */
    public List<Token> tokens() {
        return Collections.unmodifiableList(built.tokens());
    }

    /**
     * The compilation unit's element, which spans the whole text.
     *
     * @return the root element
     */
    public Element root() {
        return built.root();
    }

    /**
     * The element of a tree.
     *
     * @param tree one of this file's trees
     *
     * @return its element, or {@code null} when the tree has no text
     */
    public Element element(Tree tree) {
        return built.elements().get(tree);
    }

    /**
     * The first significant token in a tree's span.
     *
     * @param tree a tree with text
     *
     * @return the token
     */
    public Token firstToken(Tree tree) {
        Element element = required(tree);
        Token token = tokenAt(element.start());
        while (token.isTrivia()) {
            token = built.tokens().get(token.index() + 1);
        }
        return token;
    }

    /**
     * The last significant token in a tree's span.
     *
     * @param tree a tree with text
     *
     * @return the token
     */
    public Token lastToken(Tree tree) {
        Element element = required(tree);
        Token token = tokenAt(element.end() - 1);
        while (token.isTrivia()) {
            token = built.tokens().get(token.index() - 1);
        }
        return token;
    }

    /**
     * The next significant token.
     *
     * @param token a token of this file
     *
     * @return the next token that is not trivia, or {@code null} at the end
     */
    public Token nextSignificant(Token token) {
        for (int i = token.index() + 1; i < built.tokens().size(); i++) {
            if (!built.tokens().get(i).isTrivia()) {
                return built.tokens().get(i);
            }
        }
        return null;
    }

    /**
     * The previous significant token.
     *
     * @param token a token of this file
     *
     * @return the previous token that is not trivia, or {@code null} at the start
     */
    public Token previousSignificant(Token token) {
        for (int i = token.index() - 1; i >= 0; i--) {
            if (!built.tokens().get(i).isTrivia()) {
                return built.tokens().get(i);
            }
        }
        return null;
    }

    /**
     * The token that holds an offset.
     *
     * @param offset an offset inside the text
     *
     * @return the token
     */
    public Token tokenAt(int offset) {
        List<Token> tokens = built.tokens();
        int low = 0;
        int high = tokens.size() - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (tokens.get(middle).start() <= offset) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return tokens.get(low);
    }

    /**
     * The 1-based line of an offset.
     *
     * @param offset an offset in the text, or its length
     *
     * @return the line
     */
    public int line(int offset) {
        return lineOf(lineStarts, offset);
    }

    /**
     * The 1-based column of an offset, in UTF-16 characters, a tab counting as one.
     *
     * @param offset an offset in the text
     *
     * @return the column
     */
    public int column(int offset) {
        return offset - lineStarts[line(offset) - 1] + 1;
    }

    /**
     * The spaces and tabs that begin the line holding an offset.
     *
     * @param offset an offset in the text
     *
     * @return the indentation
     */
    public String indentationAt(int offset) {
        String text = source.text();
        int start = lineStarts[line(offset) - 1];
        int end = start;
        while (end < text.length() && (text.charAt(end) == ' ' || text.charAt(end) == '\t')) {
            end++;
        }
        return text.substring(start, end);
    }

    /**
     * The terminator of the line holding an offset, or a line feed for a last line without one.
     *
     * @param offset an offset in the text
     *
     * @return the line terminator
     */
    public String lineTerminatorAt(int offset) {
        String text = source.text();
        int end = contentEnd(offset);
        if (end >= text.length()) {
            return "\n";
        }
        return text.startsWith("\r\n", end) ? "\r\n" : text.substring(end, end + 1);
    }

    /**
     * The text from an offset to the end of its line, without the terminator.
     *
     * @param offset an offset in the text
     *
     * @return the rest of the line
     */
    public String restOfLine(int offset) {
        return source.text().substring(offset, contentEnd(offset));
    }

    /**
     * How often each quirk alternative was used in this file.
     *
     * @return the counts by quirk name
     */
    public Map<String, Integer> quirkUses() {
        return quirkUses;
    }

    /**
     * The text rebuilt from the tokens, encoded with the source's charset and byte order mark.
     *
     * @return the bytes
     */
    public byte[] bytes() {
        StringBuilder text = new StringBuilder(source.text().length());
        for (Token token : built.tokens()) {
            text.append(token.text());
        }
        return source.encode(text.toString());
    }

    /**
     * Applies edits to the text and reads the result, at the same source level.
     *
     * @param edits replacements whose ends are token boundaries; insertions at one offset keep their order
     *
     * @return the new model, or the reason the result is declined
     *
     * @throws IllegalArgumentException when edits overlap or an edit ends inside a token
     */
    public Outcome edit(List<Edit> edits) {
        String text = source.text();
        List<Edit> sorted = new ArrayList<>(edits);
        sorted.sort(Comparator.comparingInt(Edit::start).thenComparingInt(Edit::end));
        StringBuilder result = new StringBuilder(text.length() + 64);
        int position = 0;
        for (Edit edit : sorted) {
            if (edit.start() < position) {
                throw new IllegalArgumentException("Overlapping edits at offset " + edit.start());
            }
            if (!isBoundary(edit.start()) || !isBoundary(edit.end())) {
                throw new IllegalArgumentException("An edit ends inside a token: " + edit);
            }
            result.append(text, position, edit.start()).append(edit.replacement());
            position = edit.end();
        }
        result.append(text, position, text.length());
        return Syntax.read(new SourceText(result.toString(), source.bom(), source.charset()), options);
    }

    /**
     * Whether an offset lies between two tokens, where an edit may start or end.
     *
     * @param offset the offset
     *
     * @return whether it is a boundary
     */
    private boolean isBoundary(int offset) {
        return offset == source.text().length() || offset <= source.text().length() && tokenAt(
            offset
        ).start() == offset;
    }

    /**
     * The element of a tree, which must have one.
     *
     * @param tree a tree
     *
     * @return its element
     */
    private Element required(Tree tree) {
        Element element = element(tree);
        if (element == null) {
            throw new IllegalArgumentException("The tree has no text: " + tree.getKind());
        }
        return element;
    }

    /**
     * The offset where the line holding an offset ends, before its line terminator.
     *
     * @param offset the offset
     *
     * @return the line's content end
     */
    private int contentEnd(int offset) {
        String text = source.text();
        int line = line(offset);
        int end = line < lineStarts.length ? lineStarts[line] : text.length();
        while (end > lineStarts[line - 1] && (text.charAt(end - 1) == '\n' || text.charAt(end - 1) == '\r')) {
            end--;
        }
        return end;
    }

    /**
     * The offset where each line starts. A line ends after LF, CR, or CRLF.
     *
     * @param text a text
     *
     * @return the start offsets of its lines
     */
    static int[] lineStarts(String text) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                continue;
            }
            if (c == '\n' || c == '\r') {
                starts.add(i + 1);
            }
        }
        int[] result = new int[starts.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = starts.get(i);
        }
        return result;
    }

    /**
     * The 1-based line holding an offset.
     *
     * @param lineStarts the start offsets of the lines
     * @param offset an offset
     *
     * @return its line
     */
    static int lineOf(int[] lineStarts, int offset) {
        int low = 0;
        int high = lineStarts.length - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (lineStarts[middle] <= offset) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low + 1;
    }
}
