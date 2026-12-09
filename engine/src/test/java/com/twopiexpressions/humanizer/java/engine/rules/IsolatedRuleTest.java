// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Exact expected output and findings using one production rule per recording.
 */
@Tag("isolated-rule")
class IsolatedRuleTest {

    @Test
    void operatorLine() throws IOException {
        Rule rule = rule(Operators.LINE);
        expectSample(
            rule,
            Texts.BASE.toBuilder().stringLiteralReflow(false).build(),
            "isolated-operator-line",
            "OperatorLines.java"
        );
        expectSample(rule, "CarriageOperator.java");
        expectSample(
            rule, Texts.BASE.toBuilder().stringLiteralReflow(true).build(), "operator-line-reflow", "QuotedRows.java"
        );
    }

    @Test
    void multilineBodyBraces() throws IOException {
        Rule rule = rule(Braces.BRACES);
        expectSample(rule, "BodyForms.java");
        expectSample(rule, "BodyCarriage.java");
    }

    @Test
    void straySemicolon() throws IOException {
        Rule rule = rule(Contents.STRAY_SEMICOLON);
        expectSample(rule, "Punctuation.java");
        expectSample(rule, "ImportBoundary.java");
    }

    @Test
    void markersCloseTogether() throws IOException {
        Rule rule = rule(Blocks.TOGETHER);
        expectSample(rule, "SharedMarkers.java");
    }

    private static void expectSample(Rule rule, String fileName) throws IOException {
        expectSample(rule, Texts.BASE, "isolated-" + rule.id(), fileName);
    }

    private static void expectSample(
        Rule rule, Configuration config, String topic, String fileName
    ) throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");
        Path expectations = samples.resolve("expected").resolve(topic);
        String input = Files.readString(samples.resolve("input").resolve(topic).resolve(fileName));
        String expected = Files.readString(expectations.resolve(fileName));
        Pattern diagnostics = Pattern.compile(
            "(?m)^" + Pattern.quote(fileName) + ":(\\d+): warning: \\[" + Pattern.quote(rule.id()) + "\\] (.+)$"
        );
        Remaining[] remaining = (
            diagnostics.matcher(Files.readString(expectations.resolve("report.txt"))).results()
            .map(match -> new Remaining(Integer.parseInt(match.group(1)), match.group(2))).toArray(Remaining[]::new)
        );
        expect(rule, config, fileName, input, expected, remaining);
    }

    @Test
    void finalNewline() {
        Rule rule = rule(Contents.FINAL_NEWLINE);
        String input = "class T {}";
        var allowed = Texts.BASE.toBuilder().finalNewline(Configuration.FinalNewline.ALLOWED).build();
        var forced = Texts.BASE.toBuilder().finalNewline(Configuration.FinalNewline.FORCED).build();
        var prohibited = Texts.BASE.toBuilder().finalNewline(Configuration.FinalNewline.PROHIBITED).build();

        expect(rule, allowed, input, input);
        expect(rule, forced, "", "");
        expect(rule, forced, input, input + "\n");
        expect(rule, forced, input + "\r", input + "\r");
        expect(rule, forced, "class T {\r}", "class T {\r}\r");
        expect(rule, prohibited, input, input);
        for (String terminator : List.of("\n", "\r", "\r\n")) {
            expect(rule, prohibited, input + terminator, input);
        }
    }

    @Test
    void literalControlCharacter() {
        Rule rule = rule(Contents.CONTROL_CHARACTER);
        String text = """
            class T {
                int limit = 4;
                String ordinary = "becomes visible";
                String letters = "%s";
                char back = '%s';
                String form = "%s";
                char fallback = '%s';
                String textBlock = \"\"\"
                    untouched%s
                    \"\"\";
            }
            """.formatted('\t', '\b', '\f', (char) 1, '\t');
        expect(
            rule,
            Texts.BASE,
            text,
            text,
            new Remaining(4, "A literal spells control characters as escapes: \\t"),
            new Remaining(5, "A literal spells control characters as escapes: \\b"),
            new Remaining(6, "A literal spells control characters as escapes: \\f"),
            new Remaining(7, "A literal spells control characters as escapes: \\u0001")
        );
    }

    @Test
    void longSuffix() {
        Rule rule = rule(Contents.LONG_SUFFIX);
        String before = "class T { long a = 10l, b = 3L, c = -4l, d = 5\\u006c, e = \\u0036l; int count = 1; }";
        String after = "class T { long a = 10L, b = 3L, c = -4L, d = 5\\u006c, e = \\u0036L; int count = 1; }";
        expect(rule, Texts.BASE, before, after);
    }

    @Test
    void trailingWhitespace() {
        Rule rule = rule(Whitespace.TRAILING);
        String input = "class T {  \r\n\r\n  \r\n    /* notes  \r\n      keep the original tab\t\r\n    */\r\n}\t";
        String expected = "class T {\r\n\r\n  \r\n    /* notes  \r\n      keep the original tab\t\r\n    */\r\n}";
        expect(rule, Texts.BASE, input, expected);
    }

    @Test
    void indentationCharacters() {
        Rule rule = rule(Blocks.CHARACTERS);
        String text = "class T {\n\tint left;\n \tint right;\n\t int aligned;\n \t\n    /* notes\n \t preserve */\n}\n";
        String spaces = (
            "class T {\n    int left;\n    int right;\n     int aligned;\n \t\n    /* notes\n \t preserve */\n}\n"
        );
        String tabs = "class T {\n\tint left;\n\tint right;\n\t int aligned;\n \t\n    /* notes\n \t preserve */\n}\n";
        expect(rule, Texts.BASE, text, spaces);
        var tab = Texts.BASE.toBuilder().indent(new Configuration.Indent(true, 0)).build();
        expect(rule, tab, text, tabs);
    }

    @Test
    void blankLineRun() {
        Rule rule = rule(Blocks.BLANK_RUN);
        String before = "class T {\n\n\n\n    /* notes\n\n\n    */\n}\n  ";
        String one = "class T {\n\n    /* notes\n\n\n    */\n}\n  ";
        String two = "class T {\n\n\n    /* notes\n\n\n    */\n}\n  ";
        expect(rule, Texts.BASE, before, one);
        expect(rule, Texts.BASE.toBuilder().maxBlankLines(2).build(), before, two);
        expect(rule, Texts.BASE, "class T {}\n\n\n", "class T {}\n\n");
    }

    @Test
    void blankLineIndentation() {
        Rule rule = rule(Blocks.BLANK);
        String input = (
            "class T {\n\n    void close() {\n\n    }\n\n    void comment() {\n\n    /* boundary */ }\n\n}\n  "
        );
        String expected = (
            "class T {\n    \n    void close() {\n        \n    }\n    \n    void comment() {\n"
            + "    \n    /* boundary */ }\n    \n}\n  "
        );
        var indented = Texts.BASE.toBuilder().blankLines(Configuration.BlankLines.INDENTED).build();
        expect(rule, indented, input, expected);
        expect(rule, Texts.BASE, expected, input);
        String comment = "class T {\n    /* Keep these spaces.\n  \n     */\n\n    int n;\n}\n";
        expect(rule, indented, comment, comment.replace("*/\n\n", "*/\n    \n"));
    }

    @Test
    void closingMarkerLine() {
        Rule rule = rule(Blocks.CLOSING_LINE);
        String input = """
            class T {
                int[] close = {
                    1, 2};
                int[] blocked = {
                    3, 4 /* separator */ };
                int[] same = { 5 };
                int[] already = {
                    6
                };
                int[] startsWithCode = { 7,
                    8 };
            }
            """;
        expect(
            rule,
            Texts.BASE,
            input,
            input.replace("1, 2};", "1, 2\n    };"),
            new Remaining(6, "'}' starts a line, because its '{' ends one")
        );
    }

    @Test
    void continuationKeyword() {
        Rule rule = rule(Continuations.KEYWORD);
        String input = """
            class T {
                void run(boolean flag) {
                    if (flag) {}
                    else {}
                    do {}
                    while (flag);
                    while (flag) {}
                    try {}
                    catch (RuntimeException ex) {}
                    /* keep this note */ finally {}
                    if (flag) go();
                    else go();
                }
                void go() {}
            }
            """;
        String output = (
            input.replace("{}\n        else {}", "{} else {}")
            .replace("do {}\n        while", "do {} while").replace("try {}\n        catch", "try {} catch")
        );
        expect(
            rule,
            Texts.BASE,
            input,
            output,
            new Remaining(7, "'finally' continues the statement before it, so it does not begin a line"),
            new Remaining(9, "'else' continues the statement before it, so it does not begin a line")
        );
    }

    @Test
    void emptyBlock() {
        Rule rule = rule(Contents.EMPTY_BLOCK);
        String input = """
            class T {
                T() {}
                void empty() {}
                void nonempty() {
                    if (true) {}
                    if (false) { /* intended */ }
                    if (true) { call(); }
                }
                void call() { int ok = 0; }
                static {}
            }
            """;
        String finding = "An empty block holds at least a comment that says why it is empty";
        expect(rule, Texts.BASE, input, input, new Remaining(5, finding), new Remaining(10, finding));
        var strict = (
            Texts.BASE.toBuilder()
            .emptyMethodBodies(Configuration.EmptyBody.COMMENTED)
            .emptyConstructorBodies(Configuration.EmptyBody.COMMENTED).build()
        );
        expect(
            rule,
            strict,
            input,
            input,
            new Remaining(2, finding),
            new Remaining(3, finding),
            new Remaining(5, finding),
            new Remaining(10, finding)
        );
    }

    @Test
    void lineCommentSpace() {
        Rule rule = rule(Whitespace.LINE_COMMENT);
        String before = (
            "//head\r/* prior *///next\rclass T {\r    int a;//one\r    int b; //two\r    int c;\t//three\r"
            + "//\r// $already\r//$NON-NLS-1$\r//noinspection Example\r////guide\r}\n//last"
        );
        String expected = (
            "// head\r/* prior */// next\rclass T {\r    int a; // one\r    int b; // two\r"
            + "    int c;\t// three\r//\r// $already\r//$NON-NLS-1$\r//noinspection Example\r////guide\r}\n// last"
        );
        expect(rule, Texts.BASE, before, expected);
    }

    @Test
    void casePlacement() {
        Rule rule = rule(Blocks.CASE);
        String input = """
            class T {
                void clause(int key) {
                    switch (key) { case 1: break;
                        default: break;
                    }
                    switch (key) { default: break; }
                }
                int expression(int key) {
                    return switch (key) { /* relates to case 1 */ case 1 -> 2;
                        default -> 3;
                    };
                }
            }
            """;
        expect(
            rule,
            Texts.BASE,
            input,
            input.replace("{ case 1", "{\n            case 1"),
            new Remaining(10, "A case label starts its line")
        );
    }

    @Test
    void openingMarkerLine() {
        Rule rule = rule(Blocks.OPENING_LINE);
        String input = """
            class T {
                Object[] withCode = { 1,
                    2 };
                Object[] withLiteral = { 3
                    , 4 };
                Object[] nested() {
                    return new Object[] { new int[] { 5,
                        6 } };
                }
                String text() {
                    return String.valueOf(\"\"\"
                        a text block starts here
                        \"\"\");
                }
                int sum(int a, int b) { return a + b; }
                int escaped() {
                    return sum(\\u000a 1,
                        2);
                }
                int escapedComment() {
                    return sum( // ends at the escape\\u000a 1,
                        2);
                }
            }
            """;
        String expected = (
            input.replace("{ 1,", "{\n        1,")
            .replace("{ 3", "{\n        3")
            .replace("{ 5,", "{\n            5,")
        );
        String finding = "The content of '(' spans lines, so '(' ends its line";
        expect(rule, Texts.BASE, input, expected, new Remaining(20, finding), new Remaining(24, finding));
    }

    @Test
    void topLevelTypeName() {
        Rule rule = rule(Declarations.TYPE_NAME);
        String text = "class T {}\n;\ninterface Peer {}";
        expect(
            rule,
            Texts.BASE,
            "pkg/T.java",
            text,
            text,
            new Remaining(3, "A top-level type not named after its file, 'T', belongs in a file of its own")
        );
        for (String filename : List.of("T.txt", ".java", "7T.java", "T-list.java")) {
            expect(rule, Texts.BASE, filename, text, text);
        }
    }

    private static Rule rule(String id) {
        assertThat(id).isEqualTo(System.getProperty("humanizer.isolatedRule"));
        return Rules.standard().stream().filter(rule -> rule.id().equals(id)).findFirst().orElseThrow();
    }

    private record Remaining(int line, String message) {}

    private static void expect(
        Rule rule, Configuration config, String input, String expected, Remaining... remaining
    ) {
        expect(rule, config, "T.java", input, expected, remaining);
    }

    private static void expect(
        Rule rule, Configuration config, String fileName, String input, String expected, Remaining... remaining
    ) {
        Engine engine = new Engine(config, List.of(rule));
        var result = engine.repair(Texts.model(input, fileName));
        assertThat(result.model().text()).as("output for %s", rule.id()).isEqualTo(expected);
        assertThat(result.remaining()).allSatisfy(finding -> {
            assertThat(finding.rule()).isEqualTo(rule.id());
            assertThat(finding.repairable()).isFalse();
        });
        assertThat(result.remaining()).extracting(finding -> new Remaining(finding.line(), finding.message()))
        .containsExactly(remaining);

        assertThat(result.passes()).extracting(pass -> pass.rule()).allMatch(rule.id()::equals);
        var repeated = engine.repair(result.model());
        assertThat(repeated.passes()).isEmpty();
        assertThat(repeated.remaining()).isEqualTo(result.remaining());
    }
}
