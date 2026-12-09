// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import com.twopiexpressions.humanizer.java.conformance.source.Comment;
import java.util.ArrayList;
import java.util.List;

/**
 * Normalizes comment text so that moved, re-wrapped, and re-marked comments compare equal.
 */
public final class CommentText {

    /**
     * Not instantiable: static members only.
     */
    private CommentText() {
        // Static methods only.
    }

    /**
     * A comment's text without markers. A line comment loses {@code //}, or {@code ///} for a Markdown one. A
     * traditional comment loses {@code /*} with any stars right after it, a final {@code *}{@code /} with any stars
     * right before it, and on each line after the first, the leading whitespace and stars. As javac does, the text of
     * {@code /**}{@code /} is {@code /}.
     *
     * @param comment the comment
     */
    public static String strip(Comment comment) {
        String text = comment.text();

        return switch (comment.kind()) {
            case LINE -> text.substring(2);
            case MARKDOWN -> text.substring(3);
            case BLOCK, DOC -> stripTraditional(text);
        };
    }

    /**
     * The words of comments, in order.
     *
     * @param comments the comments
     */
    public static List<String> words(List<Comment> comments) {
        List<String> words = new ArrayList<>();

        for (Comment comment : comments) {
            for (String word : strip(comment).split("\\s+")) {
                if (!word.isEmpty()) {
                    words.add(word);
                }
            }
        }
        return words;
    }

    /**
     * Text with surrounding whitespace removed and inner whitespace collapsed to single spaces.
     *
     * @param text the text
     */
    public static String collapse(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }

    /**
     * A traditional comment's text without its markers and margins.
     *
     * @param text the comment
     *
     * @return its text
     */
    private static String stripTraditional(String text) {
        if (text.equals("/**/")) {
            return "/";
        }
        boolean closed = text.length() >= 4 && text.endsWith("*/");
        String body = closed ? text.substring(2, text.length() - 2) : text.substring(2);
        int start = 0;
        int end = body.length();

        while (start < end && body.charAt(start) == '*') {
            start++;
        }
        while (closed && end > start && body.charAt(end - 1) == '*') {
            end--;
        }
        String[] lines = body.substring(start, end).split("\r\n|\r|\n", -1);
        StringBuilder stripped = new StringBuilder(lines[0]);

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].stripLeading();
            int lead = 0;

            while (lead < line.length() && line.charAt(lead) == '*') {
                lead++;
            }
            stripped.append('\n').append(line, lead, line.length());
        }
        return stripped.toString();
    }
}
