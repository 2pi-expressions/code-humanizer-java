// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Finds the comments and literals of Java source text, independently of javac and of any formatter backend.
 */
public final class JavaLexer {

    /**
     * Not instantiable: static members only.
     */
    private JavaLexer() {
        // Static methods only.
    }

    /**
     * Lexes raw source text without a byte order mark.
     *
     * @param raw the file's text, before Unicode escapes are translated
     */
    public static Lexed lex(String raw) {
        Translation translation = Translation.of(raw);
        String s = translation.chars();
        List<Comment> comments = new ArrayList<>();
        List<Literal> literals = new ArrayList<>();
        int i = 0;

        while (i < s.length()) {
            char c = s.charAt(i);
            char next = i + 1 < s.length() ? s.charAt(i + 1) : '\0';
            int end;

            if (c == '/' && next == '/') {
                end = lineEnd(s, i);
                Comment.Kind kind = s.startsWith("///", i) ? Comment.Kind.MARKDOWN : Comment.Kind.LINE;
                comments.add(comment(translation, kind, i, end));
            } else if (c == '/' && next == '*') {
                int close = s.indexOf("*/", i + 2);
                end = close < 0 ? s.length() : close + 2;
                // javac reads every comment starting with /** as a doc comment, even /**/.
                boolean doc = s.startsWith("/**", i);
                comments.add(comment(translation, doc ? Comment.Kind.DOC : Comment.Kind.BLOCK, i, end));
            } else if (s.startsWith("\"\"\"", i)) {
                end = textBlockEnd(s, i + 3);
                literals.add(new Literal(Literal.Kind.TEXT_BLOCK, translation.raw(i), translation.raw(end)));
            } else if (c == '"' || c == '\'') {
                end = quotedEnd(s, i + 1, c);
                Literal.Kind kind = c == '"' ? Literal.Kind.STRING : Literal.Kind.CHARACTER;
                literals.add(new Literal(kind, translation.raw(i), translation.raw(end)));
            } else {
                end = i + 1;
            }
            i = end;
        }
        return new Lexed(comments, literals);
    }

    /**
     * A comment between translated offsets, with its raw offsets.
     *
     * @param translation the translation of Unicode escapes
     * @param kind the comment's kind
     * @param start its translated start
     * @param end its translated end
     *
     * @return the comment
     */
    private static Comment comment(Translation translation, Comment.Kind kind, int start, int end) {
        String text = translation.chars().substring(start, end);
        return new Comment(kind, translation.raw(start), translation.raw(end), text);
    }

    /**
     * The end of the line a line comment runs to.
     *
     * @param s the translated text
     * @param from the comment's start
     *
     * @return the offset of the line's terminator, or the text's end
     */
    private static int lineEnd(String s, int from) {
        int end = from;

        while (end < s.length() && s.charAt(end) != '\n' && s.charAt(end) != '\r') {
            end++;
        }
        return end;
    }

    /**
     * The end of a text block.
     *
     * @param s the translated text
     * @param from the offset after its opening delimiter
     *
     * @return the offset after its closing delimiter
     */
    private static int textBlockEnd(String s, int from) {
        int j = from;

        while (j < s.length()) {
            if (s.charAt(j) == '\\') {
                j += 2;
            } else if (s.startsWith("\"\"\"", j)) {
                return j + 3;
            } else {
                j++;
            }
        }
        return s.length();
    }

    /**
     * The end of a string or character literal.
     *
     * @param s the translated text
     * @param from the offset after its opening quote
     * @param quote the quote character
     *
     * @return the offset after its closing quote
     */
    private static int quotedEnd(String s, int from, char quote) {
        int j = from;

        while (j < s.length()) {
            char c = s.charAt(j);

            if (c == '\\') {
                j += 2;
            } else if (c == quote) {
                return j + 1;
            } else if (c == '\n' || c == '\r') {
                return j;
            } else {
                j++;
            }
        }
        return s.length();
    }

    /**
     * Raw text with its Unicode escapes translated, and the raw offset of each translated character.
     *
     * @param chars the translated characters
     * @param offsets the raw offset of each translated character, followed by the raw length
     */
    private record Translation(String chars, int[] offsets) {

        /**
         * Translates a text's Unicode escapes, as javac does before lexing.
         *
         * @param raw the text
         *
         * @return the translation
         */
        static Translation of(String raw) {
            StringBuilder chars = new StringBuilder(raw.length());
            int[] offsets = new int[raw.length() + 1];
            int count = 0;
            int backslashes = 0;
            int i = 0;

            while (i < raw.length()) {
                char c = raw.charAt(i);

                if (c == '\\' && backslashes % 2 == 0 && i + 1 < raw.length() && raw.charAt(i + 1) == 'u') {
                    int digits = i + 1;

                    while (digits < raw.length() && raw.charAt(digits) == 'u') {
                        digits++;
                    }
                    if (digits + 4 <= raw.length() && isHex(raw, digits)) {
                        offsets[count++] = i;
                        chars.append((char) Integer.parseInt(raw, digits, digits + 4, 16));
                        i = digits + 4;
                        backslashes = 0;
                        continue;
                    }
                }
                backslashes = c == '\\' ? backslashes + 1 : 0;
                offsets[count++] = i;
                chars.append(c);
                i++;
            }
            offsets[count] = raw.length();
            return new Translation(chars.toString(), Arrays.copyOf(offsets, count + 1));
        }

        /**
         * The raw offset of a translated one.
         *
         * @param index the translated offset
         *
         * @return the raw offset
         */
        int raw(int index) {
            return offsets[index];
        }

        /**
         * Whether four hexadecimal digits follow an offset, as a Unicode escape needs.
         *
         * @param raw the text
         * @param from the offset
         *
         * @return whether they do
         */
        private static boolean isHex(String raw, int from) {
            for (int k = from; k < from + 4; k++) {
                if (Character.digit(raw.charAt(k), 16) < 0) {
                    return false;
                }
            }
            return true;
        }
    }
}
