// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration.LiteralReflow;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.RepairScope;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Texts;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.ReadOptions;
import com.twopiexpressions.humanizer.java.syntax.Syntax;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.List;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks repairs against Java's compiler and runtime as well as against exact formatted source.
 */
class StringLiteralReflowTest {

    private static final Path SAMPLES = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");
    private static final Path INPUT = SAMPLES.resolve("input/string-literal-reflow/ReflowValues.java");
    private static final Path EXPECTED = SAMPLES.resolve("expected/string-literal-reflow/ReflowValues.java");

    @TempDir
    Path output;

    @Test
    void compilesTheOriginalAndTheReflowedFixtureWithIdenticalValues() throws Exception {
        try (
            URLClassLoader original = compile(INPUT, "before");
            URLClassLoader reflowed = compile(EXPECTED, "after")
        ) {
            Class<?> before = original.loadClass("ReflowValues");
            Class<?> after = reflowed.loadClass("ReflowValues");
            for (var field : before.getFields()) {
                String value = (String) field.get(null);
                String formatted = (String) after.getField(field.getName()).get(null);
                assertThat(formatted).as(field.getName()).isEqualTo(value).isSameAs(value);
            }
            assertThat(after.getMethod("mix", int.class).invoke(null, 11))
            .isEqualTo(before.getMethod("mix", int.class).invoke(null, 11));

            var withNull = after.getMethod("withNull");

            assertThat(withNull.invoke(null)).isEqualTo(before.getMethod("withNull").invoke(null))
            .isNotSameAs(withNull.invoke(null));

            assertThat(after.getMethod("receiver").invoke(null)).isEqualTo(before.getMethod("receiver").invoke(null));
            var classify = after.getMethod("classify", String.class);

            assertThat(
                classify.invoke(null, "The settings for this source tree live in a checked-in configuration file")
            )
            .isEqualTo("configured");

            assertThat(classify.invoke(null, "other")).isEqualTo("unknown");
        }
    }

    @Test
    void automaticallyReflowsProseAndReservesQueryReflowForTheOnSetting() throws Exception {
        Path input = SAMPLES.resolve("input/string-reflow-auto/ReflowAuto.java");
        Path expected = SAMPLES.resolve("expected/string-reflow-auto/ReflowAuto.java");
        String source = Files.readString(input);
        var config = Texts.BASE.toBuilder().maxLineLength(68).stringLiteralReflow(LiteralReflow.AUTO).build();
        String auto = Texts.repair(source, config, LongLines.rules());
        String on = Texts.repair(source, config.toBuilder().stringLiteralReflow(true).build(), LongLines.rules());

        assertThat(auto).isEqualTo(Files.readString(expected)).contains("String SQL = \"select");
        assertThat(on).contains("String SQL = (\n").doesNotContain("String SQL = \"select");

        try (
            URLClassLoader original = compile(input, "auto-before");
            URLClassLoader reflowed = compile(expected, "auto-after")
        ) {
            Class<?> before = original.loadClass("ReflowAuto");
            Class<?> after = reflowed.loadClass("ReflowAuto");
            for (var field : before.getFields()) {
                assertThat(after.getField(field.getName()).get(null)).as(field.getName()).isSameAs(field.get(null));
            }
        }
    }

    @Test
    void classifiesTheDecodedCompositionAndKeepsItsRuntimeValue() throws Exception {
        Path input = SAMPLES.resolve("input/string-reflow-composed/RecomposedStrings.java");
        Path expected = SAMPLES.resolve("expected/string-reflow-composed/RecomposedStrings.java");
        var config = Texts.BASE.withMaxLineLength(82);
        String repaired = Texts.repair(Files.readString(input), config, LongLines.rules());

        assertThat(repaired).isEqualTo(Files.readString(expected));
        assertThat(repaired).contains("https://example.org/manual(overview)?lang=fr&tab=install");

        try (
            URLClassLoader original = compile(input, "composed-before");
            URLClassLoader reflowed = compile(expected, "composed-after")
        ) {
            Class<?> before = original.loadClass("RecomposedStrings");
            Class<?> after = reflowed.loadClass("RecomposedStrings");
            for (var field : before.getFields()) {
                assertThat(after.getField(field.getName()).get(null)).as(field.getName()).isSameAs(field.get(null));
            }
            for (String name : List.of("dynamic", "independent")) {
                assertThat(after.getMethod(name, String.class).invoke(null, " supplied at runtime"))
                .isEqualTo(before.getMethod(name, String.class).invoke(null, " supplied at runtime"));
            }
        }
    }

    @Test
    void leavesAnOversizedWhitespaceOnlyRowWithoutAWordBoundary() {
        String source = "class T {\n    String row = \"First row\\n" + " ".repeat(50) + "\";\n}\n";
        var config = Texts.BASE.toBuilder().maxLineLength(32).stringLiteralReflow(true).build();

        assertThat(StringLiteralReflow.edits(new Layout(Texts.model(source), config))).isEmpty();
    }

    @Test
    void classifiesALongCompoundWithoutExhaustingTheStack() {
        assertThat(Prose.looksLikeProse("a'".repeat(10_000) + "a")).isFalse();
    }

    @Test
    void preservesSourceCharsetAndUsesThePhysicalLineTerminator() throws Exception {
        String source = Files.readString(INPUT).replace("\n", "\r\n");
        ReadOptions options = ReadOptions.of("ReflowValues.java").withCharset(StandardCharsets.US_ASCII);
        var parsed = (Outcome.Read) Syntax.read(source.getBytes(StandardCharsets.US_ASCII), options);
        Engine engine = new Engine(
            Texts.BASE.toBuilder().maxLineLength(64).stringLiteralReflow(true).build(), Rules.standard()
        );

        var repaired = engine.repair(parsed.model());
        String encoded = new String(repaired.model().bytes(), StandardCharsets.US_ASCII);
        assertThat(encoded).contains("\\u00e9").contains("\\ud83d\\ude00").doesNotContain("é", "😀");
        assertThat(encoded.replace("\r\n", "")).doesNotContain("\r", "\n");
        assertThat(engine.repair(repaired.model()).model().text()).isEqualTo(repaired.model().text());
        assertThat(encoded).isNotEqualTo(source);
    }

    @Test
    void respectsOffAndASelectionWithinAConcatenation() {
        String source = """
            class T {
                String label = "Add the normalized case and the general statement"
                    + " before checking discrepancies for the next release";
            }
            """;
        var model = Texts.model(source);
        var disabled = Texts.BASE.toBuilder().maxLineLength(55).stringLiteralReflow(false).build();
        var rule = LongLines.rules();
        var enabled = disabled.toBuilder().stringLiteralReflow(true).build();
        var engine = new Engine(enabled, rule);
        BitSet onlySecondLineOfExpression = new BitSet();
        onlySecondLineOfExpression.set(3);

        assertThat(new Engine(disabled, rule).repair(model).model().text()).isEqualTo(source);
        var result = engine.repair(model, new RepairScope(onlySecondLineOfExpression, RepairScope.Spillover.STRICT));
        assertThat(result.model().text()).isEqualTo(source);
        assertThat(engine.repair(model).model().text()).contains("String label = (\n").isNotEqualTo(source);
    }

    @Test
    void usesTheNearbyTerminatorForAnUnterminatedLastLine() {
        String source = (
            "class T {\r\n"
            + "    String label = \"Print a detailed report for the current definition\"; }"
        );
        var config = Texts.BASE.toBuilder().maxLineLength(46).stringLiteralReflow(true).build();
        assertThat(Texts.repair(source, config, LongLines.rules())).isEqualTo(
            "class T {\r\n"
            + "    String label = (\r\n"
            + "        \"Print a detailed report for the\" +\r\n"
            + "        \" current definition\"\r\n"
            + "    ); }"
        );
    }

    @Test
    void canReflowAFileWithNoPhysicalLineTerminator() {
        String source = "class T { String label = \"A short account of the relevant details and circumstances\"; }";
        var config = Texts.BASE.toBuilder().maxLineLength(52).stringLiteralReflow(true).build();
        assertThat(Texts.repair(source, config, LongLines.rules())).isEqualTo(
            "class T { String label = (\n"
            + "    \"A short account of the relevant details and\" +\n"
            + "    \" circumstances\"\n"
            + "); }"
        );
    }

    @Test
    void protectsMixedPhysicalTerminatorsInsideConcatenations() {
        String source = """
            class T {
                String label = "An overview of the issue and proposed approach" +
                    " some example scenarios to examine" +
                    " and a detailed explanation";
            }
            """.replace("approach\" +\n", "approach\" +\r\n");
        var config = Texts.BASE.toBuilder().maxLineLength(45).stringLiteralReflow(true).build();
        int boundary = source.indexOf("\n", source.indexOf("scenarios"));
        var edits = StringLiteralReflow.edits(new Layout(Texts.model(source), config));
        assertThat(edits.values()).isNotEmpty().allSatisfy(edit -> {
            assertThat(edit.start() > boundary || edit.end() <= boundary).isTrue();
        });
    }

    @Test
    void textBlockFixturesRetainValuesAndInterningAcrossPhysicalLineEndings() throws Exception {
        Path input = SAMPLES.resolve("format/input/TextBlockReflow.java");
        String expected = Files.readString(SAMPLES.resolve("format/expected/TextBlockReflow.java"));

        try (URLClassLoader original = compile(input, "text-block-original")) {
            Class<?> before = original.loadClass("TextBlockReflow");
            List<String> lineEndings = List.of("\n", "\r\n", "\r");
            for (int i = 0; i < lineEndings.size(); i++) {
                Path source = Files.createDirectory(output.resolve("text-block-source-" + i));
                Path fixture = source.resolve("TextBlockReflow.java");
                Files.writeString(fixture, expected.replace("\n", lineEndings.get(i)));
                try (URLClassLoader reflowed = compile(fixture, "text-block-classes-" + i)) {
                    Class<?> after = reflowed.loadClass("TextBlockReflow");
                    for (var field : before.getFields()) {
                        assertThat(after.getField(field.getName()).get(null)).as(field.getName()).isSameAs(
                            field.get(null)
                        );
                    }
                }
            }
        }
    }

    private URLClassLoader compile(Path fixture, String directory) throws Exception {
        Path classes = Files.createDirectory(output.resolve(directory));
        int status = ToolProvider.getSystemJavaCompiler().run(
            null, null, null, "-d", classes.toString(), fixture.toString()
        );
        assertThat(status).as(fixture.toString()).isZero();
        return new URLClassLoader(new URL[] { classes.toUri().toURL() }, null);
    }
}
