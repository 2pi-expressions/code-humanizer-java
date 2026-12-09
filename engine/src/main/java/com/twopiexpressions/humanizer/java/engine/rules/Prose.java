// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Classifies complete, decoded constant strings before a reflow can edit their spelling.
 */
final class Prose {

    // Possessive repetitions bound the regex stack even for very long compound words.
    private static final Pattern WORD = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_.])\\p{L}[\\p{L}\\p{M}]*+(?:['’\\-]\\p{L}[\\p{L}\\p{M}]*+)*+"
        + "(?![\\p{L}\\p{M}\\p{N}_]|\\.\\p{L})"
    );

    private static final Set<String> FUNCTION_WORDS = Set.of(
        "a", "an", "are", "as", "at", "be", "been", "by", "for", "from", "had", "has", "have", "in", "into", "is",
        "it", "of", "on", "our", "so", "some", "that", "the", "their", "these", "this", "to", "was", "we", "were",
        "when", "which", "with", "you", "your"
    );

    private static final Pattern CONNECTOR = Pattern.compile(
        "\\b(?:a|an|the|some|your|our|this|these|we|you)\\s+\\p{L}|\\b(?:so we|before (?:you|the)|has been)\\b",
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern SENTENCE_CASE = Pattern.compile("^\\p{Lu}\\p{Ll}+(?:\\b|[’'])");
    private static final Pattern UNCASED_START = Pattern.compile("^\\p{Lo}");
    private static final Pattern SENTENCE_END = Pattern.compile("[.?!…。！？؟][\"'”’)]*+$");
    private static final Pattern PERIOD_SPACE = Pattern.compile("\\.(?=\\s)");

    private static final Pattern IDENTIFIER = Pattern.compile(
        "[\\p{L}\\p{M}\\p{N}][._][\\p{L}\\p{M}]|\\p{Ll}\\p{Lu}|\\p{L}\\d+(?=\\b)"
    );

    private static final Pattern CALL = Pattern.compile("[\\p{L}\\p{N}_][(\\[]");
    private static final Pattern OPERATOR = Pattern.compile("=>|->|::|[=<>|&*^$@;]");
    private static final Pattern DELIMITER = Pattern.compile("[{}\\[\\]()]");
    private static final Pattern FLAG = Pattern.compile("(?<!\\S)--?[\\p{L}][\\p{L}\\p{N}-]*+");
    private static final Pattern ESCAPE = Pattern.compile("\\\\(?:[\\\\\"'nrtudbsw]|[^\\p{L}\\p{N}\\s])|\"\"");

    private static final Pattern SHELL = Pattern.compile(
        "^(?:echo|printf|export|source|exec|sudo|curl|wget|git|cd|chmod|mkdir|rm|docker|kubectl|python3?|bash|sh)\\s"
    );

    private static final Pattern SQL = Pattern.compile(
        "^(?:select\\b.*\\b(?:from|where|as)\\b|with\\b.*\\bas\\s*\\(|update\\b.*\\bset\\b"
        + "|(?:merge|insert)\\s+into\\b|delete\\s+from\\b"
        + "|(?:alter|create|drop)\\s+(?:table|index|view|schema)\\b)",

        Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.DOTALL
    );

    private static final Pattern UTILITY = Pattern.compile(
        "(?<!\\S)(?:[\\p{L}][\\p{L}\\p{N}-]*+:)?[\\p{L}][\\p{L}\\p{N}]*+(?:-[\\p{L}\\p{N}]++)++(?=\\s|$)"
    );

    private static final Pattern SETTING = Pattern.compile("^[\\p{L}\\p{N}_.-]+:\\s");

    private static final Pattern MARKUP = Pattern.compile(
        "</?[\\p{L}][\\p{L}\\p{N}:.-]*+(?:\\s[^<>]*+|/)?\\s*>|<!--|<!DOCTYPE"
        + "|\\{\\{|\\{%|\\{#|<%|=>|\\|>|&&|\\|\\||```",

        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DIRECTIVE = Pattern.compile(
        "^(?:#!|//|\\[\\w+\\]$|(?:const|let|var)\\s+[^=]+="
        + "|(?:def|class|function)\\s+[^\\s(]+\\(|(?:import|from)\\s+[\\p{L}_.]+\\s+import\\b)"
    );

    private static final Pattern ATTRIBUTE = Pattern.compile(
        "(?:\\bon\\p{Lu}\\w*|\\bclassName|@click|v-if|v-for|\\*ngIf|\\[\\(ngModel\\)\\]|th:each|x-data|on:click)\\s*="
    );

    private static final Pattern INTRODUCTION = Pattern.compile(":\\h++");
    private static final Pattern QUERY_SYNTAX = Pattern.compile("[=<>*]|[\\p{L}\\p{N}]_[\\p{L}\\p{N}]");

    private static final Pattern PLACEHOLDER = Pattern.compile(
        "\\$?\\{[\\p{L}\\p{N}_][\\p{L}\\p{N}_.-]*+}|%(?:\\d+\\$)?(?:\\.\\d+)?[a-zA-Z]"
    );

    enum Signal {
        BIAS, WORDS, FUNCTION_WORDS, CONNECTORS, SENTENCE_CASE, SENTENCE_END, PERIOD_SPACE, IDENTIFIERS, CALLS,
        OPERATORS, DELIMITERS, FLAGS, ESCAPES, SQL, SHELL, UTILITIES, URL, NUMERIC,
    }

    record Evidence(double[] signals, boolean protectedStructure) {
    }

    private Prose() {
    }

    static boolean looksLikeProse(String value) {
        Evidence evidence = evidence(value);
        return accepted(evidence, ProseModel.COEFFICIENTS);
    }

    static boolean accepted(Evidence evidence, double[] weights) {
        return (
            !evidence.protectedStructure()
            && evidence.signals()[Signal.WORDS.ordinal()] >= 4.0 / 12
            && score(evidence.signals(), weights) >= ProseModel.THRESHOLD
        );
    }

    static double score(double[] signals, double[] weights) {
        double score = 0;
        for (int i = 0; i < signals.length; i++) {
            score += signals[i] * weights[i];
        }
        return score;
    }

    static Evidence evidence(String value) {
        var urls = ReflowUrls.find(value);
        String withoutUrls = ReflowUrls.without(value, urls);
        String content = PLACEHOLDER.matcher(withoutUrls).replaceAll(" ").strip();
        boolean structured = (
            MARKUP.matcher(withoutUrls).find() || ATTRIBUTE.matcher(withoutUrls).find()
            || content.contains("${") || structuredRows(value, withoutUrls)
        );
        int words = 0;
        int functionWords = 0;
        var word = WORD.matcher(content);
        while (word.find()) {
            words++;
            if (FUNCTION_WORDS.contains(word.group().toLowerCase(Locale.ROOT))) {
                functionWords++;
            }
        }
        boolean sentenceEnd = SENTENCE_END.matcher(content).find();
        boolean sentenceStart = (
            SENTENCE_CASE.matcher(content).find()
            || sentenceEnd && UNCASED_START.matcher(content).find()
        );
        double[] signals = {
            1,
            Math.min(words, 12) / 12.0,
            Math.min(functionWords, 6) / 6.0,
            count(CONNECTOR, content, 3) / 3.0,
            bit(sentenceStart),
            bit(sentenceEnd),
            count(PERIOD_SPACE, content, 3) / 3.0,
            count(IDENTIFIER, content, 5) / 5.0,
            count(CALL, content, 4) / 4.0,
            count(OPERATOR, content, 12) / 12.0,
            count(DELIMITER, content, 8) / 8.0,
            count(FLAG, content, 4) / 4.0,
            count(ESCAPE, content, 4) / 4.0,
            bit(SQL.matcher(content).find()),
            bit(content.lines().anyMatch(line -> SHELL.matcher(line.stripLeading()).find())),
            count(UTILITY, content, 5) / 5.0,
            bit(!urls.isEmpty()),
            Math.min(content.codePoints().filter(Character::isDigit).count(), 15) / 15.0,
        };
        return new Evidence(signals, structured);
    }

    private static boolean structuredRows(String text, String syntax) {
        String indentation = null;
        int settings = 0;
        var lines = text.lines().iterator();
        var syntaxLines = syntax.lines().iterator();
        while (lines.hasNext()) {
            String line = lines.next();
            String code = syntaxLines.next().stripLeading();
            String content = line.stripLeading();
            if (content.isEmpty()) {
                continue;
            }
            String indent = line.substring(0, line.length() - content.length());
            if (indentation == null) {
                indentation = indent;
            } else if (!indentation.equals(indent)) {
                return true;
            }
            if (code.stripTrailing().endsWith(";") || structuredCode(code, 0)) {
                return true;
            }
            var introductions = INTRODUCTION.matcher(code);
            while (introductions.find()) {
                if (structuredCode(code, introductions.end())) {
                    return true;
                }
            }
            if (SETTING.matcher(code).find() && ++settings >= 2) {
                return true;
            }
        }
        return false;
    }

    private static boolean structuredCode(String row, int start) {
        int end = row.length();
        return (
            DIRECTIVE.matcher(row).region(start, end).find()
            || SQL.matcher(row).region(start, end).find() && QUERY_SYNTAX.matcher(row).region(start, end).find()
            || start > 0 && SHELL.matcher(row).region(start, end).find() && FLAG.matcher(row).region(start, end).find()
        );
    }

    private static int count(Pattern pattern, String content, int max) {
        int found = 0;
        var match = pattern.matcher(content);
        while (found < max && match.find()) {
            found++;
        }
        return found;
    }

    private static int bit(boolean value) {
        return value ? 1 : 0;
    }
}
