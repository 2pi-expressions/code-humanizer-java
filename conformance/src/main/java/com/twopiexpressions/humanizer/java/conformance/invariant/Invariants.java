// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.source.JavaLexer;
import com.twopiexpressions.humanizer.java.conformance.source.JavaSource;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.source.Lexed;
import com.twopiexpressions.humanizer.java.conformance.source.LineEndings;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import com.twopiexpressions.humanizer.java.conformance.transform.Application;
import com.twopiexpressions.humanizer.java.conformance.transform.RepairLoopException;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Evaluates invariants I1 to I8, and the lexer cross-check, for one file and one transform.
 */
public final class Invariants {

    /**
     * The outcome of an evaluation.
     *
     * @param failures the hard failures
     * @param discrepancies the discrepancies, which are reported but do not fail a run
     */
    public record Result(List<HardFailure> failures, List<Discrepancy> discrepancies) {
    }

    /**
     * Not instantiable: static members only.
     */
    private Invariants() {
        // Static methods only.
    }

    /**
     * Evaluates the invariants.
     *
     * @param unit the input
     * @param inputTree the input parsed by javac
     * @param first the transform applied to the input
     * @param second the transform applied to the first output; ignored when the first application threw
     *
     * @return the failures and discrepancies
     */
    public static Result evaluate(SourceUnit unit, ParsedSource inputTree, Application first, Application second) {
        List<HardFailure> failures = new ArrayList<>();
        List<Discrepancy> discrepancies = new ArrayList<>();
        Result result = new Result(failures, discrepancies);

        if (inputTree.parsed()) {
            LexerCrossCheck.check(inputTree, JavaLexer.lex(inputTree.text()))
            .ifPresent(problem -> failures.add(new HardFailure("LEXER_DISAGREES", "input: " + problem)));
        }
        if (first.crash() != null) {
            failures.add(crash(first.crash(), "The transform threw "));
            return result;
        }
        byte[] input = unit.bytes();
        byte[] output = first.result().output();
        boolean same = Arrays.equals(input, output);
        checkStatus(first.result().status(), same, failures);
        checkIdempotence(output, second, failures);

        if (!same && first.result().regions().isPresent()) {
            String inputText = JavaSource.decode(input).text();
            String outputText = JavaSource.decode(output).text();

            Confinement.violation(inputText, outputText, first.result().regions().get())
            .ifPresent(problem -> failures.add(new HardFailure("I9", problem)));
        }

        if (same) {
            return result;
        }
        if (!inputTree.parsed()) {
            failures.add(new HardFailure("I2", "The input does not parse, but the output differs from it"));
            return result;
        }
        if (!checkEncoding(input, output, failures)) {
            return result;
        }
        String outputText = JavaSource.decode(output).text();
        checkLineEndings(inputTree.text(), outputText, failures);
        ParsedSource outputTree = Javac.parse(outputText, unit.sourceLevel(), unit.fileName());

        if (!outputTree.parsed()) {
            failures.add(new HardFailure("I2", "The output does not parse: " + outputTree.errors().getFirst()));
            return result;
        }
        checkProgram(inputTree, outputTree, failures);
        checkComments(inputTree, outputTree, failures, discrepancies);
        return result;
    }

    /**
     * I1: an unchanged result has the input's bytes, and a changed one differs.
     *
     * @param status what the transform said it did
     * @param same whether the output equals the input
     * @param failures the hard failures to add to
     */
    private static void checkStatus(TransformResult.Status status, boolean same, List<HardFailure> failures) {
        HardFailure failure = switch (status) {
            case UNCHANGED -> same ? null : new HardFailure("I1", "An UNCHANGED result differs from the input");
            case CHANGED -> same ? new HardFailure("I1", "A CHANGED result equals the input") : null;
            case UNSUPPORTED -> same ? null : new HardFailure("I8", "An UNSUPPORTED result differs from the input");
        };
        if (failure != null) {
            failures.add(failure);
        }
    }

    /**
     * I3: transforming the output again yields it unchanged.
     *
     * @param output the output
     * @param second the second application
     * @param failures the hard failures to add to
     */
    private static void checkIdempotence(byte[] output, Application second, List<HardFailure> failures) {
        if (second.crash() != null) {
            failures.add(crash(second.crash(), "The transform threw on its own output: "));
        } else if (!Arrays.equals(second.result().output(), output)) {
            failures.add(new HardFailure("I3", "Transforming the output changed it again"));
        }
    }

    /**
     * A repair loop is reported as its own kind; anything else a transform throws fails I8.
     *
     * @param crash what was thrown
     * @param what which step threw it
     */
    private static HardFailure crash(Throwable crash, String what) {
        if (crash instanceof RepairLoopException loop) {
            return new HardFailure(loop.kind(), loop.getMessage());
        }
        return new HardFailure("I8", what + crash);
    }

    /**
     * I4: the output is UTF-8, with a byte order mark exactly when the input has one.
     *
     * @param input the input's bytes
     * @param output the output's bytes
     * @param failures the hard failures to add to
     *
     * @return whether the output decodes, so that the text checks can run
     */
    private static boolean checkEncoding(byte[] input, byte[] output, List<HardFailure> failures) {
        if (JavaSource.hasBom(input) != JavaSource.hasBom(output)) {
            String what = JavaSource.hasBom(input) ? "The byte order mark was removed" : "A byte order mark was added";
            failures.add(new HardFailure("I4", what));
        }
        if (!JavaSource.isValidUtf8(output)) {
            failures.add(new HardFailure("I4", "The output is not valid UTF-8"));
            return false;
        }
        return true;
    }

    /**
     * I5: the output keeps the input's line endings.
     *
     * @param input the input's text
     * @param output the output's text
     * @param failures the hard failures to add to
     */
    private static void checkLineEndings(String input, String output, List<HardFailure> failures) {
        LineEndings before = LineEndings.of(input);
        LineEndings after = LineEndings.of(output);
        Set<String> added = new TreeSet<>(after.styles());
        added.removeAll(before.styles());

        if (!added.isEmpty()) {
            failures.add(new HardFailure("I5", "The output adds line-ending styles " + added));
        }
        if (before.finalLineEnding() != after.finalLineEnding()) {
            String what = (
                before.finalLineEnding() ? "The final line ending was removed" : "A final line ending was added"
            );
            failures.add(new HardFailure("I5", what));
        }
    }

    /**
     * I6: the output has the input's canonical tree.
     *
     * @param input the parsed input
     * @param output the parsed output
     * @param failures the hard failures to add to
     */
    private static void checkProgram(ParsedSource input, ParsedSource output, List<HardFailure> failures) {
        String before = CanonicalTree.of(input);
        String after = CanonicalTree.of(output);

        if (!before.equals(after)) {
            failures.add(new HardFailure("I6", "The program changed " + difference(before, after)));
        }
    }

    /**
     * I7: the comments survive, documentation comments with their declarations.
     *
     * @param input the parsed input
     * @param output the parsed output
     * @param failures the hard failures to add to
     * @param discrepancies the discrepancies to add to, such as comments reordered
     */
    private static void checkComments(
        ParsedSource input,
        ParsedSource output,
        List<HardFailure> failures,
        List<Discrepancy> discrepancies
    ) {
        Lexed lexedInput = JavaLexer.lex(input.text());
        Lexed lexedOutput = JavaLexer.lex(output.text());

        LexerCrossCheck.check(output, lexedOutput)
        .ifPresent(problem -> failures.add(new HardFailure("LEXER_DISAGREES", "output: " + problem)));

        Map<String, String> docsBefore = DocComments.of(input);
        Map<String, String> docsAfter = DocComments.of(output);

        if (!docsBefore.equals(docsAfter)) {
            failures.add(
                new HardFailure("I7", "A doc comment moved or changed: " + docDifference(docsBefore, docsAfter))
            );
        }
        List<String> wordsBefore = CommentText.words(lexedInput.comments());
        List<String> wordsAfter = CommentText.words(lexedOutput.comments());

        if (wordsBefore.equals(wordsAfter)) {
            return;
        }
        Map<String, Integer> countsBefore = counts(wordsBefore);
        Map<String, Integer> countsAfter = counts(wordsAfter);

        if (countsBefore.equals(countsAfter)) {
            discrepancies.add(
                new Discrepancy(
                    Discrepancy.Kind.COMMENT_REORDERED, "-", 0, "", "Comment words are in a different order"
                )
            );
        } else {
            failures.add(new HardFailure("I7", "Comment words changed: " + wordDifference(countsBefore, countsAfter)));
        }
    }

    /**
     * How often each word occurs.
     *
     * @param words the words
     *
     * @return the counts
     */
    private static Map<String, Integer> counts(List<String> words) {
        Map<String, Integer> counts = new HashMap<>();

        for (String word : words) {
            counts.merge(word, 1, Integer::sum);
        }
        return counts;
    }

    /**
     * The words lost and the words added between two counts.
     *
     * @param before the input's counts
     * @param after the output's counts
     *
     * @return the difference, for a message
     */
    private static String wordDifference(Map<String, Integer> before, Map<String, Integer> after) {
        return "lost " + excess(before, after) + ", added " + excess(after, before);
    }

    /**
     * The words one count has more of than another.
     *
     * @param of the count that may have more
     * @param over the other count
     *
     * @return the excess words
     */
    private static List<String> excess(Map<String, Integer> of, Map<String, Integer> over) {
        List<String> excess = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : new TreeMap<>(of).entrySet()) {
            if (entry.getValue() > over.getOrDefault(entry.getKey(), 0) && excess.size() < 5) {
                excess.add(entry.getKey());
            }
        }
        return excess;
    }

    /**
     * The first declaration whose documentation comment differs.
     *
     * @param before the input's comments by declaration
     * @param after the output's comments by declaration
     *
     * @return the difference, for a message
     */
    private static String docDifference(Map<String, String> before, Map<String, String> after) {
        Set<String> keys = new TreeSet<>(before.keySet());
        keys.addAll(after.keySet());
        // checkComments asks only about unequal maps, and two unequal maps differ at a key of their union.
        String key = keys.stream().filter(name -> !Objects.equals(before.get(name), after.get(name))).findFirst().get();
        return key + " had " + quote(before.get(key)) + " and has " + quote(after.get(key));
    }

    /**
     * Text quoted for a message, shortened.
     *
     * @param text the text
     *
     * @return the quote
     */
    private static String quote(String text) {
        if (text == null) {
            return "none";
        }
        return "'" + (text.length() <= 60 ? text : text.substring(0, 57) + "...") + "'";
    }

    /**
     * Where two canonical forms first differ, with some context from each.
     *
     * @param before the earlier text
     * @param after the member to follow
     */
    static String difference(String before, String after) {
        int i = 0;
        int limit = Math.min(before.length(), after.length());

        while (i < limit && before.charAt(i) == after.charAt(i)) {
            i++;
        }
        return "at canonical offset " + i + ": '" + excerpt(before, i) + "' became '" + excerpt(after, i) + "'";
    }

    /**
     * The text around an offset, for a message.
     *
     * @param text the text
     * @param at the offset
     *
     * @return the excerpt
     */
    private static String excerpt(String text, int at) {
        return text.substring(Math.max(0, at - 40), Math.min(text.length(), at + 40));
    }
}
