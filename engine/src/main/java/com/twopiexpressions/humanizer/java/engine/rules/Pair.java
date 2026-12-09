// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.Tree;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.List;

/**
 * Two adjacent significant tokens and what lies between them.
 *
 * @param left the first token
 * @param right the second token
 * @param lineBreak whether a line break lies between them, in whitespace or inside a comment
 * @param comment whether a comment lies between them
 * @param space whether whitespace lies between them
 */
record Pair(Token left, Token right, boolean lineBreak, boolean comment, boolean space) {

    /**
     * Every pair of adjacent significant tokens of a layout, in text order.
     *
     * @param layout the file's layout
     */
    static List<Pair> all(Layout layout) {
        List<Pair> pairs = new ArrayList<>();
        List<Token> tokens = layout.model().tokens();
        List<Token> significant = layout.significant();
        for (int i = 0; i + 1 < significant.size(); i++) {
            Token left = significant.get(i);
            Token right = significant.get(i + 1);
            boolean lineBreak = false;
            boolean comment = false;
            boolean space = false;
            for (int k = left.index() + 1; k < right.index(); k++) {
                Token between = tokens.get(k);
                if (between.kind() == TokenKind.LINE_TERMINATOR) {
                    lineBreak = true;
                } else if (between.kind().isComment()) {
                    comment = true;
                    lineBreak |= between.text().indexOf('\n') >= 0 || between.text().indexOf('\r') >= 0;
                } else {
                    // The only remaining trivia is whitespace. Control-Z is accepted only at EOF.
                    space = true;
                }
            }
            pairs.add(new Pair(left, right, lineBreak, comment, space));
        }
        return pairs;
    }

    /**
     * Whether the pair is on one line with nothing but optional whitespace between: the pairs these rules judge.
     */
    boolean judged() {
        return !lineBreak && !comment;
    }

    /**
     * Whether nothing at all lies between the tokens.
     */
    boolean touching() {
        return left.end() == right.start();
    }

    /**
     * The kind of the element that owns a token.
     *
     * @param token the token
     *
     * @return the kind
     */
    static Tree.Kind kind(Token token) {
        return token.owner().kind();
    }

    /**
     * Whether a token has a text.
     *
     * @param token the token
     * @param value the text
     *
     * @return whether they are equal
     */
    static boolean is(Token token, String value) {
        return token.value().equals(value);
    }
}
