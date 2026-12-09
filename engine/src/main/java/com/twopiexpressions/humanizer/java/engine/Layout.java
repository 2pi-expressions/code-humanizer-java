// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.syntax.Role;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A read-only view of a file's layout under a configuration: its lines, their indentation and length, and its blocks.
 * It is built once for each state of the file.
 */
public final class Layout {

    /**
     * One line of the text.
     *
     * @param number the 1-based line number
     * @param start the offset of its first character
     * @param contentEnd the offset of its terminator, or the end of the text
     * @param end the offset after its terminator
     * @param indentation the spaces and tabs that begin it
     * @param first its first significant token, or {@code null}
     * @param last its last significant token, or {@code null}
     * @param insideToken whether it starts inside a multi-line token, such as a text block or a block comment
     */
    public record Line(
        int number, int start, int contentEnd, int end, String indentation, Token first, Token last, boolean insideToken
    ) {

        /**
         * Whether the line holds code, as opposed to being blank or holding only comments.
         *
         * @return whether it has a significant token
         */
        public boolean hasCode() {
            return first != null;
        }

        /**
         * Whether the line holds only whitespace.
         *
         * @param text the file's text
         *
         * @return whether it is blank
         */
        public boolean isBlank(String text) {
            return !insideToken && text.substring(start, contentEnd).isBlank();
        }

        /**
         * Whether the line's code starts it: its first significant token is the first thing after its indentation.
         *
         * @return whether the first token follows the indentation directly
         */
        public boolean codeStarts() {
            return first != null && !insideToken && first.start() == start + indentation.length();
        }
    }

    /**
     * A pair of brackets: {@code ()}, {@code []}, <code>{}</code>, or {@code <>}.
     *
     * @param open the opening token
     * @param close the closing token
     * @param openLine the line of the opening token
     * @param closeLine the line of the closing token
     */
    public record Block(Token open, Token close, int openLine, int closeLine) {

        /**
         * Whether the block's content spans lines.
         *
         * @return whether the brackets are on different lines
         */
        public boolean multiline() {
            return openLine != closeLine;
        }
    }

    private final SourceModel model;
    private final Configuration config;
    private final List<Line> lines;
    private final List<Token> significant;
    private final List<Block> blocks;
    private final Map<Token, Block> byOpen = new HashMap<>();
    private final Map<Token, Block> byClose = new HashMap<>();

    /**
     * Builds the layout of a model.
     *
     * @param model the file
     * @param config the configuration
     */
    public Layout(SourceModel model, Configuration config) {
        this.model = Objects.requireNonNull(model, "model");
        this.config = Objects.requireNonNull(config, "config");
        this.significant = significant(model.tokens());
        this.lines = lines(model);
        this.blocks = matchBlocks(model, significant);
        for (Block block : blocks) {
            byOpen.put(block.open(), block);
            byClose.put(block.close(), block);
        }
    }

    /**
     * The file's model.
     *
     * @return the model
     */
    public SourceModel model() {
        return model;
    }

    /**
     * The configuration.
     *
     * @return the configuration
     */
    public Configuration config() {
        return config;
    }

    /**
     * The file's text.
     *
     * @return the text
     */
    public String text() {
        return model.text();
    }

    /**
     * The lines, in order; the line numbered {@code n} is at index {@code n - 1}.
     *
     * @return the lines
     */
    public List<Line> lines() {
        return lines;
    }

    /**
     * A line by its number.
     *
     * @param number the 1-based number
     *
     * @return the line
     */
    public Line line(int number) {
        return lines.get(number - 1);
    }

    /**
     * The line holding an offset.
     *
     * @param offset an offset in the text
     *
     * @return the line
     */
    public Line lineOf(int offset) {
        return line(model.line(offset));
    }

    /**
     * The line holding a token's start.
     *
     * @param token a token of the file
     *
     * @return the line
     */
    public Line lineOf(Token token) {
        return lineOf(token.start());
    }

    /**
     * Whether a token begins its line: it is the line's first significant token, and the line does not start inside a
     * multi-line token. After the end of a text block or a block comment, the next token does not begin its line.
     *
     * @param token a significant token
     *
     * @return whether it begins its line
     */
    public boolean startsLine(Token token) {
        Line line = lineOf(token);
        return !line.insideToken() && line.first() == token;
    }

    /**
     * The significant tokens, in order.
     *
     * @return the tokens that are not trivia
     */
    public List<Token> significant() {
        return significant;
    }

    /**
     * The blocks, ordered by their opening tokens.
     *
     * @return the blocks
     */
    public List<Block> blocks() {
        return blocks;
    }

    /**
     * The block a token opens.
     *
     * @param open an opening bracket
     *
     * @return the block, or {@code null}
     */
    public Block opened(Token open) {
        return byOpen.get(open);
    }

    /**
     * The block a token closes.
     *
     * @param close a closing bracket
     *
     * @return the block, or {@code null}
     */
    public Block closed(Token close) {
        return byClose.get(close);
    }

    /**
     * The width of an indentation in columns. A tab advances to the next multiple of the unit's width.
     *
     * @param indentation spaces and tabs
     *
     * @return the width
     */
    public int width(String indentation) {
        return columns(indentation, 0, config.unitWidth());
    }

    /**
     * A line's length in columns, through its last character before the terminator. A tab advances to the next
     * multiple of the tab width.
     *
     * @param line a line
     *
     * @return the length
     */
    public int length(Line line) {
        return columns(text().substring(line.start(), line.contentEnd()), 0, config.tabWidth());
    }

    /**
     * The column, from 0, at which an offset's character starts on its line, with tabs expanded as for line length.
     *
     * @param offset an offset in the text
     *
     * @return the visual column
     */
    public int visualColumn(int offset) {
        Line line = lineOf(offset);
        return visualColumn(line.start(), offset, 0);
    }

    /**
     * The column after a source range placed at a given starting column, with tabs expanded as for line length.
     *
     * @param start the first offset in the range
     * @param end the offset after the range
     * @param column the column at which the range starts
     *
     * @return the column after the range
     */
    public int visualColumn(int start, int end, int column) {
        return columns(text().substring(start, end), column, config.tabWidth());
    }

    /**
     * Indentation of a width, written with the configured unit: tabs for a tab unit, spaces otherwise.
     *
     * @param width the width in columns
     *
     * @return the indentation
     */
    public String indentation(int width) {
        if (!config.indent().tab()) {
            return " ".repeat(Math.max(0, width));
        }
        int unit = config.unitWidth();
        return "\t".repeat(Math.max(0, width) / unit) + " ".repeat(Math.max(0, width) % unit);
    }

    /**
     * A finding with its line and column.
     *
     * @param rule the rule's identifier
     * @param start the start of the range
     * @param end the end of the range
     * @param message the explanation
     * @param repairable whether repair can fix it
     *
     * @return the finding
     */
    public Finding finding(String rule, int start, int end, String message, boolean repairable) {
        return new Finding(rule, start, end, model.line(start), model.column(start), message, repairable);
    }

    /**
     * The next significant token.
     *
     * @param token a token
     *
     * @return the next token that is not trivia, or {@code null}
     */
    public Token next(Token token) {
        return model.nextSignificant(token);
    }

    /**
     * The previous significant token.
     *
     * @param token a token
     *
     * @return the previous token that is not trivia, or {@code null}
     */
    public Token previous(Token token) {
        return model.previousSignificant(token);
    }

    /**
     * The width of a text in columns, starting at a column, with tabs advancing to the next multiple of the tab width.
     *
     * @param text the text
     * @param start the column it starts at
     * @param tab the tab width
     *
     * @return the column after the text
     */
    private static int columns(String text, int start, int tab) {
        int column = start;
        for (int i = 0; i < text.length(); i++) {
            column = text.charAt(i) == '\t' ? (column / tab + 1) * tab : column + 1;
        }
        return column;
    }

    /**
     * The tokens that are not trivia: code tokens, which the rules mostly look at.
     *
     * @param tokens all tokens
     *
     * @return the significant ones, in order
     */
    private static List<Token> significant(List<Token> tokens) {
        List<Token> result = new ArrayList<>();
        for (Token token : tokens) {
            if (!token.isTrivia()) {
                result.add(token);
            }
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Splits the text into lines and records, for each, its indentation, its first and last significant tokens, and
     * whether it starts inside a multi-line token.
     *
     * @param model the file
     *
     * @return the lines, in order
     */
    private List<Line> lines(SourceModel model) {
        String text = model.text();
        List<Line> result = new ArrayList<>();
        int start = 0;
        int number = 1;
        int next = 0;
        while (true) {
            int contentEnd = start;
            while (contentEnd < text.length() && text.charAt(contentEnd) != '\n' && text.charAt(contentEnd) != '\r') {
                contentEnd++;
            }
            int end = contentEnd;
            if (end < text.length()) {
                end += text.startsWith("\r\n", end) ? 2 : 1;
            }
            int indentEnd = start;
            while (indentEnd < contentEnd && (text.charAt(indentEnd) == ' ' || text.charAt(indentEnd) == '\t')) {
                indentEnd++;
            }
            boolean inside = start > 0 && model.tokenAt(start).start() < start;
            Token first = null;
            Token last = null;
            while (next < significant.size() && significant.get(next).start() < start) {
                next++;
            }
            int k = next;
            while (k < significant.size() && significant.get(k).start() < contentEnd) {
                if (first == null) {
                    first = significant.get(k);
                }
                last = significant.get(k);
                k++;
            }
            result.add(new Line(number, start, contentEnd, end, text.substring(start, indentEnd), first, last, inside));
            if (end >= text.length()) {
                break;
            }
            start = end;
            number++;
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Pairs the opening and closing markers of the file's bracket blocks, {@code ()}, {@code []}, {@code {}}, and
     * {@code <>}, by their roles, so that the rules can ask where a block opens and closes.
     *
     * @param model the file containing the tokens
     * @param significant the significant tokens, in source order
     *
     * @return the blocks, in the order of their opening markers
     */
    static List<Block> matchBlocks(SourceModel model, List<Token> significant) {
        List<Block> result = new ArrayList<>();
        Deque<Token> open = new ArrayDeque<>();
        for (Token token : significant) {
            if (token.role() == Role.OPEN) {
                open.push(token);
            } else if (token.role() == Role.CLOSE) {
                Token opener = open.poll();
                if (opener == null || !matches(opener.value(), token.value())) {
                    throw new IllegalStateException("Unmatched '" + token.value() + "' at offset " + token.start());
                }
                result.add(new Block(opener, token, model.line(opener.start()), model.line(token.start())));
            }
        }
        Token unclosed = open.peek();
        if (unclosed != null) {
            throw new IllegalStateException("Unmatched '" + unclosed.value() + "' at offset " + unclosed.start());
        }
        result.sort((a, b) -> Integer.compare(a.open().start(), b.open().start()));
        return Collections.unmodifiableList(result);
    }

    /**
     * Whether a closing marker closes an opening one.
     *
     * @param open the opening marker's text
     * @param close the closing marker's text
     *
     * @return whether they pair
     */
    private static boolean matches(String open, String close) {
        return (
            open.equals("(") && close.equals(")") || open.equals("[") && close.equals("]")
            || open.equals("{") && close.equals("}") || open.equals("<") && close.equals(">")
        );
    }
}
