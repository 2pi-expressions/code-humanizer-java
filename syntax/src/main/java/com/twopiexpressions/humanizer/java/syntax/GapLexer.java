// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Lexes one gap: text between the spans of javac's elements. A gap never holds a literal, so the lexer knows only
 * whitespace, line terminators, comments, identifiers, keywords, operators, and separators.
 */
final class GapLexer {

    /**
     * Java's reserved keywords, which the lexer marks as keywords rather than identifiers. Contextual keywords, such as
     * {@code record} or {@code sealed}, are identifiers here; the grammars decide their role.
     */
    static final Set<String> KEYWORDS = Set.of(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue",
        "default", "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if",
        "implements", "import", "instanceof", "int", "interface", "long", "native", "new", "package", "private",
        "protected", "public", "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
        "throw", "throws", "transient", "try", "void", "volatile", "while", "true", "false", "null"
    );

    /**
     * Operators and separators, longest first.
     */
    private static final String[] OPERATORS = {
        ">>>=", "<<=", ">>=", ">>>", "...", "->", "::", "++", "--", "&&", "||", "==", "!=", "<=", ">=", "+=", "-=",
        "*=", "/=", "&=", "|=", "^=", "%=", "<<", ">>", "(", ")", "{", "}", "[", "]", ";", ",", ".", "@", "=", ">",
        "<", "!", "~", "?", ":", "+", "-", "*", "/", "&", "|", "^", "%",
    };

    /**
     * The character that MS-DOS used to end a text file, which Java accepts as the last character of a file.
     */
    private static final char CONTROL_Z = '\u001a';

    /**
     * Not instantiable: static members only.
     */
    private GapLexer() {
        // Static methods only.
    }

    /**
     * Lexes a gap.
     *
     * @param text the whole text of the file
     * @param start the gap's first offset
     * @param end the offset after the gap
     * @param operatorGap whether the gap belongs to an operator expression; elsewhere, {@code >} is always one token
     *
     * @return the gap's tokens, covering it exactly
     *
     * @throws LayerDefect when the gap holds anything else
     */
    static List<Token> lex(String text, int start, int end, boolean operatorGap) {
        Translation gap = Translation.of(text, start, end);
        String s = gap.chars();
        List<Token> tokens = new ArrayList<>();
        int i = 0;

        while (i < s.length()) {
            char c = s.charAt(i);
            int j;
            TokenKind kind;
            String value = null;

            if (c == ' ' || c == '\t' || c == '\f') {
                j = i + 1;
                while (j < s.length() && (s.charAt(j) == ' ' || s.charAt(j) == '\t' || s.charAt(j) == '\f')) {
                    j++;
                }
                kind = TokenKind.WHITESPACE;
            } else if (c == '\n' || c == '\r') {
                j = c == '\r' && i + 1 < s.length() && s.charAt(i + 1) == '\n' ? i + 2 : i + 1;
                kind = TokenKind.LINE_TERMINATOR;
            } else if (s.startsWith("//", i)) {
                j = i + 2;
                while (j < s.length() && s.charAt(j) != '\n' && s.charAt(j) != '\r') {
                    j++;
                }
                kind = s.startsWith("///", i) ? TokenKind.MARKDOWN_COMMENT : TokenKind.LINE_COMMENT;
            } else if (s.startsWith("/*", i)) {
                int close = s.indexOf("*/", i + 2);
                if (close < 0) {
                    throw new LayerDefect("gap lexer", gap.raw(i), "unterminated comment");
                }
                j = close + 2;
                kind = s.startsWith("/**", i) ? TokenKind.DOC_COMMENT : TokenKind.BLOCK_COMMENT;
            } else if (Character.isJavaIdentifierStart(s.codePointAt(i))) {
                j = identifierEnd(s, i);
                value = identifierValue(s, i, j);
                if (value.equals("non") && s.startsWith("-s", j)) {
                    int suffixEnd = identifierEnd(s, j + 1);
                    if (identifierValue(s, j + 1, suffixEnd).equals("sealed")) {
                        j = suffixEnd;
                        value = "non-sealed";
                    }
                }
                kind = (
                    value.equals("non-sealed") || KEYWORDS.contains(value)
                    ? TokenKind.KEYWORD
                    : TokenKind.IDENTIFIER
                );
            } else if (c == CONTROL_Z && gap.raw(i) == text.length() - 1) {
                j = i + 1;
                kind = TokenKind.CONTROL_Z;
            } else {
                j = operatorEnd(s, i, operatorGap);
                kind = TokenKind.OPERATOR;
                if (j < 0) {
                    String shown = c < ' ' ? String.format("\\u%04x", (int) c) : String.valueOf(c);
                    throw new LayerDefect("gap lexer", gap.raw(i), "unexpected character '" + shown + "'");
                }
            }
            int rawStart = gap.raw(i);
            int rawEnd = gap.raw(j);
            tokens.add(new Token(
                kind, rawStart, rawEnd, text.substring(rawStart, rawEnd), value != null ? value : s.substring(i, j)
            ));
            i = j;
        }
        return tokens;
    }

    /**
     * The end of an identifier that starts at an offset, by Java's rules for identifier characters.
     *
     * @param s the translated gap text
     * @param start the identifier's first character
     *
     * @return the offset after the identifier
     */
    private static int identifierEnd(String s, int start) {
        int j = start + Character.charCount(s.codePointAt(start));
        while (j < s.length() && Character.isJavaIdentifierPart(s.codePointAt(j))) {
            j += Character.charCount(s.codePointAt(j));
        }
        return j;
    }

    /**
     * Javac's spelling of an identifier or keyword. Its scanner skips ignorable BMP characters and retains
     * supplementary characters as pairs.
     *
     * @param text translated source
     * @param start the first offset of the word
     * @param end the offset after the word
     *
     * @return the spelling javac uses when comparing names
     */
    private static String identifierValue(String text, int start, int end) {
        StringBuilder value = null;
        int segment = start;
        for (int i = start; i < end; i++) {
            if (Character.isIdentifierIgnorable(text.charAt(i))) {
                if (value == null) {
                    value = new StringBuilder(end - start);
                }
                value.append(text, segment, i);
                segment = i + 1;
            }
        }
        return value == null ? text.substring(start, end) : value.append(text, segment, end).toString();
    }

    /**
     * The end of the operator or separator that starts at an offset: the longest one that matches. Within an operator
     * gap, {@code >>} and {@code >>>} are operators; elsewhere they close nested type arguments, one {@code >} each.
     *
     * @param s the translated gap text
     * @param i the operator's first character
     * @param operatorGap whether the gap is that of a binary or compound assignment operator
     *
     * @return the offset after the operator
     */
    private static int operatorEnd(String s, int i, boolean operatorGap) {
        if (!operatorGap && s.charAt(i) == '>') {
            return i + 1;
        }
        for (String operator : OPERATORS) {
            if (s.startsWith(operator, i)) {
                return i + operator.length();
            }
        }
        return -1;
    }

    /**
     * A gap's text with its Unicode escapes translated, and the raw offset of each translated character.
     *
     * @param chars the translated characters
     * @param rawOffsets for each translated character, its raw offset; one more entry gives the gap's end
     */
    record Translation(String chars, int[] rawOffsets) {

        /**
         * Translates the gap from start to end. A backslash preceded by an odd number of backslashes starts no escape.
         *
         * @param text the file's text
         * @param start the offset where the gap starts
         * @param end the offset after the gap
         *
         * @return the gap's translated text with the map back to raw offsets
         */
        static Translation of(String text, int start, int end) {
            StringBuilder chars = new StringBuilder(end - start);
            int[] offsets = new int[end - start + 1];
            int count = 0;
            int i = start;
            int backslashes = 0;

            while (i < end) {
                char c = text.charAt(i);
                if (c == '\\' && backslashes % 2 == 0 && i + 1 < end && text.charAt(i + 1) == 'u') {
                    int j = i + 1;
                    while (j < end && text.charAt(j) == 'u') {
                        j++;
                    }
                    if (j + 4 <= end && isHex(text, j, j + 4)) {
                        offsets[count++] = i;
                        chars.append((char) Integer.parseInt(text.substring(j, j + 4), 16));
                        i = j + 4;
                        backslashes = 0;
                        continue;
                    }
                }
                backslashes = c == '\\' ? backslashes + 1 : 0;
                offsets[count++] = i;
                chars.append(c);
                i++;
            }
            offsets[count] = end;
            int[] trimmed = new int[count + 1];
            System.arraycopy(offsets, 0, trimmed, 0, count + 1);
            return new Translation(chars.toString(), trimmed);
        }

        /**
         * The raw offset of a translated position, which may be the end.
         *
         * @param translated an offset in the translated text
         *
         * @return the offset in the file's text
         */
        int raw(int translated) {
            return rawOffsets[translated];
        }

        /**
         * Whether a range of text holds only hexadecimal digits, as a Unicode escape's four digits must.
         *
         * @param text the text
         * @param start the first character
         * @param end the offset after the last
         *
         * @return whether all are hexadecimal digits
         */
        private static boolean isHex(String text, int start, int end) {
            for (int k = start; k < end; k++) {
                if (Character.digit(text.charAt(k), 16) < 0) {
                    return false;
                }
            }
            return true;
        }
    }
}
