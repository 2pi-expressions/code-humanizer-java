// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.compare.Discrepancy;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.corpus.Style;
import com.twopiexpressions.humanizer.java.conformance.source.JavaSource;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import com.twopiexpressions.humanizer.java.conformance.transform.Application;
import com.twopiexpressions.humanizer.java.conformance.transform.RepairLoopException;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class InvariantsTest {

    private static final String BASE = """
        class T {
            int a = 1; // one two
            /** Doc. */
            void m() {
                if (a > 0) a++;
            }
        }
        """;

    @Test
    void anUnchangedFilePasses() {
        assertThat(kinds(evaluate(BASE, BASE))).isEmpty();
    }

    @Test
    void i1RequiresTheStatusToMatchTheBytes() {
        byte[] input = bytes(BASE);
        TransformResult unchanged = result(TransformResult.Status.UNCHANGED, bytes(BASE.replace("1;", "2;")));
        TransformResult changed = result(TransformResult.Status.CHANGED, input);

        assertThat(kinds(evaluate(input, applied(unchanged), applied(unchanged)))).contains("I1");
        assertThat(kinds(evaluate(input, applied(changed), applied(changed)))).containsExactly("I1");
    }

    @Test
    void i2RequiresTheOutputToParse() {
        assertThat(kinds(evaluate(BASE, BASE.replace("a++;", "a++")))).containsExactly("I2");
    }

    @Test
    void i2RequiresAnUnparsableInputToStayUnchanged() {
        assertThat(kinds(evaluate("class T {", "class T {}"))).containsExactly("I2");
        assertThat(kinds(evaluate("class T {", "class T {"))).isEmpty();
    }

    @Test
    void i3RequiresIdempotence() {
        TransformResult first = TransformResult.changed(bytes(BASE.replace("a++;", "{ a++; }")));
        TransformResult second = TransformResult.changed(bytes(BASE.replace("a++;", "{ { a++; } }")));

        assertThat(kinds(evaluate(bytes(BASE), applied(first), applied(second)))).containsExactly("I3");
    }

    @Test
    void i4KeepsTheByteOrderMarkAndUtf8() {
        byte[] bom = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

        assertThat(kinds(evaluate(concat(bom, bytes(BASE)), bytes(BASE)))).containsExactly("I4");
        assertThat(kinds(evaluate(bytes(BASE), concat(bytes(BASE), new byte[] { (byte) 0xFF })))).containsExactly("I4");
    }

    @Test
    void i5KeepsLineEndingStyles() {
        assertThat(kinds(evaluate(BASE, BASE.replaceFirst("\n", "\r\n")))).containsExactly("I5");
        assertThat(kinds(evaluate(BASE, BASE.stripTrailing()))).containsExactly("I5");
        assertThat(kinds(evaluate("class T {\r\n}\n", "class T {\r\n\n}\n"))).isEmpty();
    }

    @Test
    void i6DetectsAChangedProgramButNotInsertedBraces() {
        assertThat(kinds(evaluate(BASE, BASE.replace("int a", "int b")))).containsExactly("I6");
        assertThat(kinds(evaluate(BASE, BASE.replace("a++;", "{ a++; }")))).isEmpty();
    }

    @Test
    void i7DetectsLostWordsAndMovedDocComments() {
        String moved = (
            BASE
            .replace("    /** Doc. */\n    void m()", "    void m()")
            .replace("    int a = 1;", "    /** Doc. */\n    int a = 1;")
        );

        assertThat(kinds(evaluate(BASE, BASE.replace("// one two", "// one")))).containsExactly("I7");
        assertThat(kinds(evaluate(BASE, moved))).containsExactly("I7");
    }

    @Test
    void i7AcceptsMovedRemarkedAndRewrappedComments() {
        assertThat(
            kinds(evaluate(BASE, BASE.replace("    int a = 1; // one two", "    // one two\n    int a = 1;")))
        ).isEmpty();
        assertThat(kinds(evaluate(BASE, BASE.replace("// one two", "/* one two */")))).isEmpty();
        assertThat(kinds(evaluate(BASE, BASE.replace("// one two", "// one\n    // two")))).isEmpty();
    }

    @Test
    void i7ReportsReorderedCommentsAsADiscrepancy() {
        Invariants.Result result = evaluate(
            "class T {\n    int a; // first\n    int b; // second\n}\n",
            "class T {\n    int a; // second\n    int b; // first\n}\n"
        );

        assertThat(result.failures()).isEmpty();
        assertThat(result.discrepancies()).extracting(Discrepancy::kind).containsExactly(
            Discrepancy.Kind.COMMENT_REORDERED
        );
    }

    @Test
    void i8ReportsCrashesAndChangedUnsupportedResults() {
        Application crash = new Application(null, new IllegalStateException("boom"));
        TransformResult unsupported = result(TransformResult.Status.UNSUPPORTED, bytes(BASE + "\n"));

        assertThat(kinds(evaluate(bytes(BASE), crash, crash))).containsExactly("I8");
        assertThat(kinds(evaluate(bytes(BASE), applied(unsupported), applied(unsupported)))).containsExactly("I8");
    }

    @Test
    void i9ConfinesARepairToItsRegions() {
        byte[] input = bytes(BASE);
        byte[] output = bytes(BASE.replace("if (a > 0) a++;", "if (a > 0) {\n            a++;\n        }"));
        TransformResult inside = TransformResult.repaired(
            output, Set.of("r"), List.of(new TransformResult.LineRange(5, 5))
        );
        TransformResult outside = TransformResult.repaired(
            output, Set.of("r"), List.of(new TransformResult.LineRange(2, 2))
        );

        assertThat(kinds(evaluate(input, applied(inside), applied(inside)))).isEmpty();
        assertThat(kinds(evaluate(input, applied(outside), applied(outside)))).containsExactly("I9");
    }

    @Test
    void i8ReportsACrashOnTheTransformsOwnOutput() {
        Application first = applied(TransformResult.changed(bytes(BASE.replace("a++;", "{ a++; }"))));
        Application crash = new Application(null, new IllegalStateException("second"));

        assertThat(evaluate(bytes(BASE), first, crash).failures()).containsExactly(
            new HardFailure("I8", "The transform threw on its own output: java.lang.IllegalStateException: second")
        );
    }

    @Test
    void i4AndI5NameAnAddedMarkOrEnding() {
        byte[] bom = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };
        String unterminated = BASE.stripTrailing();

        assertThat(evaluate(bytes(BASE), concat(bom, bytes(BASE))).failures()).containsExactly(
            new HardFailure("I4", "A byte order mark was added")
        );
        assertThat(evaluate(unterminated, BASE).failures()).containsExactly(
            new HardFailure("I5", "A final line ending was added")
        );
    }

    @Test
    void i7NamesTheFirstChangedDocCommentAndAtMostFiveLostWords() {
        String documented = (
            "class T {\n" +
            "    /** First. */\n" +
            "    int a;\n" +
            "    /** Second. */\n" +
            "    int b; // c d e f g h i\n" +
            "}\n"
        );
        String changed = documented.replace("Second.", "Other.").replace(" // c d e f g h i", "");

        assertThat(evaluate(documented, changed).failures()).containsExactly(
            new HardFailure(
                "I7",
                (
                    "A doc comment moved or changed: /class T#1/variable b#1 had 'Second.' and has 'Other.'"
                )
            ),
            new HardFailure("I7", "Comment words changed: lost [Second., c, d, e, f], added [Other.]")
        );
    }

    @Test
    void namesWhereACanonicalFormThatIsAPrefixEnds() {
        assertThat(Invariants.difference("(CLASS)", "(CLASS)(CLASS)")).isEqualTo(
            "at canonical offset 7: '(CLASS)' became '(CLASS)(CLASS)'"
        );
    }

    @Test
    void reportsALexerThatDisagreesWithJavacAboutTheInput() {
        ParsedSource parsed = Javac.parse(BASE, 25, "T.java");
        String commented = BASE.replace("int a = 1;", "/*xxxxxx*/");
        ParsedSource mismatched = new ParsedSource(commented, parsed.unit(), parsed.trees(), List.of());
        SourceUnit unit = new SourceUnit("t", "", Path.of("unused"), Path.of("T.java"), bytes(BASE), 25, Style.HUMANE);
        Application same = applied(TransformResult.unchanged(bytes(BASE)));

        assertThat(Invariants.evaluate(unit, mismatched, same, same).failures()).containsExactly(
            new HardFailure("LEXER_DISAGREES", "input: a lexer comment overlaps INT_LITERAL '*' at offset 22")
        );
    }

    @Test
    void reportsARepairLoopAsItsOwnKind() {
        Application loop = new Application(null, new RepairLoopException(RepairLoopException.CYCLE, "a cycle"));

        assertThat(evaluate(bytes(BASE), loop, loop).failures()).containsExactly(
            new HardFailure("REPAIR_CYCLE", "a cycle")
        );
    }

    private static Invariants.Result evaluate(String input, String output) {
        return evaluate(bytes(input), bytes(output));
    }

    private static Invariants.Result evaluate(byte[] input, byte[] output) {
        boolean same = Arrays.equals(input, output);
        TransformResult result = same ? TransformResult.unchanged(input) : TransformResult.changed(output);
        return evaluate(input, applied(result), applied(result));
    }

    private static Invariants.Result evaluate(byte[] input, Application first, Application second) {
        SourceUnit unit = new SourceUnit("t", "", Path.of("unused"), Path.of("T.java"), input, 25, Style.HUMANE);
        ParsedSource tree = Javac.parse(JavaSource.decode(input).text(), 25, "T.java");
        return Invariants.evaluate(unit, tree, first, second);
    }

    private static TransformResult result(TransformResult.Status status, byte[] output) {
        return new TransformResult(status, output, Set.of(), Optional.empty());
    }

    private static Application applied(TransformResult result) {
        return new Application(result, null);
    }

    private static List<String> kinds(Invariants.Result result) {
        return result.failures().stream().map(HardFailure::kind).toList();
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] joined = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, joined, a.length, b.length);
        return joined;
    }
}
