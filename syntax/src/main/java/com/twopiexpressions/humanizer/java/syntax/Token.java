// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.util.Objects;

/**
 * A token of a file's text: a token of javac's grammar, or trivia.
 */
public final class Token {

    private final TokenKind kind;
    private final int start;
    private final int end;
    private final String text;
    private final String value;
    private final boolean textBlock;
    private int index = -1;
    private Element owner;
    private Role role;

    /**
     * Creates a token; the lexers create them, and the gap parser gives them their role and owner.
     *
     * @param kind what kind of token
     * @param start its first offset
     * @param end the offset after it
     * @param text its raw text
     * @param value its translated spelling, without ignorable identifier characters
     */
    Token(TokenKind kind, int start, int end, String text, String value) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.start = start;
        this.end = end;
        this.text = text;
        this.value = value;
        this.textBlock = kind == TokenKind.LITERAL && startsTextBlock(text);
    }

    /**
     * The token's kind.
     *
     * @return the kind
     */
    public TokenKind kind() {
        return kind;
    }

    /**
     * The offset of the token's first character in the text.
     *
     * @return the start offset
     */
    public int start() {
        return start;
    }

    /**
     * The offset after the token's last character in the text.
     *
     * @return the end offset
     */
    public int end() {
        return end;
    }

    /**
     * The token's text as it is in the file, with any Unicode escapes.
     *
     * @return the raw text
     */
    public String text() {
        return text;
    }

    /**
     * The token's spelling with Unicode escapes translated and ignorable identifier characters removed.
     *
     * @return the translated text
     */
    public String value() {
        return value;
    }

    /**
     * Whether this literal starts with a Java text block delimiter after Unicode translation.
     *
     * @return true for a text block literal
     */
    public boolean isTextBlock() {
        return textBlock;
    }

    private static boolean startsTextBlock(String raw) {
        int quotes = 0;

        while (quotes < raw.length() && raw.charAt(quotes) == '"') {
            quotes++;
            if (quotes == 3) {
                return true;
            }
        }

        return (
            raw.startsWith("\\u", quotes)
            && GapLexer.Translation.of(raw, 0, raw.length()).chars().startsWith("\"\"\"")
        );
    }

    /**
     * The token's position in the file's token list.
     *
     * @return the index
     */
    public int index() {
        return index;
    }

    /**
     * The element the token belongs to.
     *
     * @return the owner
     */
    public Element owner() {
        return owner;
    }

    /**
     * What the token does in its owner, or {@code null} for trivia.
     *
     * @return the role
     */
    public Role role() {
        return role;
    }

    /**
     * Whether the token is trivia: whitespace, a line terminator, a comment, or a final Control-Z.
     *
     * @return whether it is trivia
     */
    public boolean isTrivia() {
        return kind.isTrivia();
    }

    /**
     * Sets the token's position in the file's token list, once the list is complete.
     *
     * @param newIndex the position
     */
    void index(int newIndex) {
        index = newIndex;
    }

    /**
     * Gives the token to the element whose gap holds it, once its grammar matched.
     *
     * @param newOwner the element
     */
    void owner(Element newOwner) {
        owner = newOwner;
    }

    /**
     * Gives the token its role, once its grammar matched.
     *
     * @param newRole the role
     */
    void role(Role newRole) {
        role = newRole;
    }

    @Override
    public String toString() {
        return kind + "[" + start + "," + end + ")" + (role == null ? "" : " " + role) + " '" + text + "'";
    }
}
