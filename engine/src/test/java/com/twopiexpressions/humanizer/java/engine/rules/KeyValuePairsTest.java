// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Settings;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Key-value lists, such as the arguments of {@code Map.of}, were judged as plain lists: a map that spanned lines was
 * repaired to one key or value per line, which hides which value belongs to which key. These tests run every standard
 * rule, so that the block layout and long-line rules settle with the key-value layouts.
 */
class KeyValuePairsTest {

    private static final Configuration NARROW = Texts.BASE.toBuilder().maxLineLength(50).build();

    private static final Configuration PREFERRED = (
        NARROW.toBuilder()
        .keyValueAlignment(Configuration.KeyValueAlignment.PREFERRED)
        .build()
    );

    @Test
    void movesKeysAndValuesPastMultilineCommentsWithoutEditingTheComments() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");
        Path example = Path.of("key-value-multiline-comments/CommentBetweenPairs.java");
        String source = Files.readString(samples.resolve("input").resolve(example));
        String expected = Files.readString(samples.resolve("expected").resolve(example));
        Configuration config = Settings.configuration(Map.of("blank-lines", "empty", "max-line-length", "100"));
        Engine engine = new Engine(config, Rules.standard());
        var model = Texts.model(source, example.getFileName().toString());

        assertThat(engine.check(model)).filteredOn(finding -> finding.rule().equals(KeyValuePairs.LAYOUT))
        .singleElement().matches(Finding::repairable);

        assertThat(engine.repair(model).model().text()).isEqualTo(expected);
    }

    @Test
    void configuredSelectorAlignsStringPairsAndPreservesCase() {
        final Configuration configured = Settings.configuration(Map.of(
            "key-value-methods", "LOG.with", "blank-lines", "empty", "max-line-length", "120"
        ));
        final String split = """
            class T {
                Object a = LOG.with(
                    "requestId",
                    "request-42",
                    "transactionId",
                    "transaction-7"
                ).openScope("transaction");

                Object b = log.with(
                    "first",
                    "second",
                    "third",
                    "fourth"
                );
            }
            """;
        final String aligned = split.replace(
            """
                    "requestId",
                    "request-42",
                    "transactionId",
                    "transaction-7"
            """,
            """
                    "requestId",     "request-42",
                    "transactionId", "transaction-7"
            """
        );

        assertThat(repair(split, configured)).isEqualTo(aligned);
        assertThat(repair(aligned, configured)).isEqualTo(aligned);
        assertThat(Settings.configuration(Settings.values(configured))).isEqualTo(configured);
    }

    @Test
    void acceptsMapsOnOneLineAndPairsInTheCompactForm() {
        String text = """
            class T {
                Object a = Map.of("one", 1, "eleven", 11);
                Object b = Map.of("key", 1);

                Object c = Map.of(
                    "one", 1, "eleven", 11
                );
            }
            """;

        assertThat(rules(text, Texts.BASE)).isEmpty();
    }

    @Test
    void acceptsPairsOnLinesOfTheirOwnWithAlignedValues() {
        String text = """
            class T {
                Object m = Map.of(
                    "one",       1,
                    "eleven",   11,
                    "hundred", 100
                );
            }
            """;

        assertThat(rules(text, Texts.BASE)).isEmpty();
    }

    @Test
    void alignsNumbersOnTheirDecimalPointsOrOnTheRight() {
        String text = """
            class T {
                Object m = Map.of(
                    "a", 1.5,
                    "bb", 10.25,
                    "c", 3,
                    "d", -2,
                    "e", 7L
                );
            }
            """;

        List<Finding> findings = check(text, Texts.BASE);
        assertThat(findings).extracting(Finding::rule).containsExactly(KeyValuePairs.LAYOUT);
        assertThat(findings.get(0).message()).contains("on their decimal points, or on the right for integers");
        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "a",   1.5,
                    "bb", 10.25,
                    "c",   3,
                    "d",  -2,
                    "e",   7L
                );
            }
            """);
    }

    @Test
    void alignsNumericKeysOnTheirDecimalPointsOrOnTheRight() {
        String text = """
            class T {
                Object a = Map.of(1.5, "a",
                    10.25, "b", 3, "c");

                Object b = Map.of(1, 10,
                    100, 1);
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object a = Map.of(
                     1.5,  "a",
                    10.25, "b",
                     3,    "c"
                );

                Object b = Map.of(
                      1, 10,
                    100,  1
                );
            }
            """);
        assertThat(repair(text, Texts.BASE.withNumericAlignment(false))).isEqualTo("""
            class T {
                Object a = Map.of(
                    1.5,   "a",
                    10.25, "b",
                    3,     "c"
                );

                Object b = Map.of(
                    1,   10,
                    100, 1
                );
            }
            """);
    }

    @Test
    void alignsValuesOnTheLeftWhenNotAllAreNumbersOrNumericAlignmentIsOff() {
        String mixed = """
            class T {
                Object m = Map.of(
                    "one",     1,
                    "eleven",  ELEVEN,
                    "hundred", 100
                );
            }
            """;
        String numbers = """
            class T {
                Object m = Map.of(
                    "one",     1,
                    "eleven",  11,
                    "hundred", 100
                );
            }
            """;

        assertThat(rules(mixed, Texts.BASE)).isEmpty();
        assertThat(rules(numbers, Texts.BASE.toBuilder().numericAlignment(false).build())).isEmpty();
    }

    @Test
    void alignsNumbersOnTheLeftWhenAligningThemOnTheRightWouldNotFit() {
        String right = """
            class T {
                Object m = Map.of(
                    "a",         1,
                    "bb", 123456789
                );
            }
            """;
        String left = """
            class T {
                Object m = Map.of(
                    "a",  1,
                    "bb", 123456789
                );
            }
            """;
        Configuration config = Texts.BASE.toBuilder().maxLineLength(23).build();

        assertThat(rules(left, config)).isEmpty();
        assertThat(repair(right, config)).isEqualTo(left);
    }

    @Test
    void alignsTheValuesOfPairsThatShareLines() {
        String text = """
            class T {
                Object m = Map.of(
                    "one", 1,
                    "eleven", 11,
                    "hundred", 100
                );
            }
            """;

        List<Finding> findings = check(text, Texts.BASE);
        assertThat(findings).extracting(Finding::rule).containsExactly(KeyValuePairs.LAYOUT);
        assertThat(findings.get(0).message()).contains("aligned after its longest key");
        assertThat(findings.get(0).line()).isEqualTo(3);
        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "one",       1,
                    "eleven",   11,
                    "hundred", 100
                );
            }
            """);
    }

    @Test
    void putsEachPairOfAMapWithOneElementPerLineOnALineOfItsOwn() {
        String text = """
            class T {
                Object m = Map.of(
                    "one",
                    1,
                    "eleven",
                    11
                );
            }
            """;

        assertThat(rules(text, Texts.BASE)).containsExactly(KeyValuePairs.LAYOUT);
        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "one",     1,
                    "eleven", 11
                );
            }
            """);
    }

    @Test
    void putsEachPairOfAWrappedMapOnALineOfItsOwn() {
        String text = """
            class T {
                Object m = Map.of("one", 1,
                    "eleven", 11, "hundred", 100);
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "one",       1,
                    "eleven",   11,
                    "hundred", 100
                );
            }
            """);
    }

    @Test
    void putsAKeyAndItsValueOnLinesOfTheirOwnWhenAlignedPairsDoNotFit() {
        String text = """
            class T {
                Object m = Map.of(
                    "a", "a value that is long",
                    "a-much-longer-key", "x"
                );
            }
            """;

        List<Finding> findings = check(text, NARROW);
        assertThat(findings).extracting(Finding::rule).containsExactly(KeyValuePairs.LAYOUT);
        assertThat(findings.get(0).message()).contains("each key and each value is on a line of its own");
        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "a",
                        "a value that is long",
                    "a-much-longer-key",
                        "x"
                );
            }
            """);
    }

    @Test
    void dropsTheAlignmentWhenPreferredAndOnlyPairsWithoutItFit() {
        String split = """
            class T {
                Object m = Map.of(
                    "a",
                        "a value that is long",
                    "a-much-longer-key",
                        "x"
                );
            }
            """;
        String unaligned = """
            class T {
                Object m = Map.of(
                    "a", "a value that is long",
                    "a-much-longer-key", "x"
                );
            }
            """;

        assertThat(rules(unaligned, PREFERRED)).isEmpty();
        assertThat(repair(split, PREFERRED)).isEqualTo(unaligned);
    }

    @Test
    void alignsTheValuesWhenPreferredAndAlignedPairsFit() {
        String text = """
            class T {
                Object m = Map.of(
                    "a", "value",
                    "a-longer-key", "x"
                );
            }
            """;

        assertThat(repair(text, PREFERRED)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "a",            "value",
                    "a-longer-key", "x"
                );
            }
            """);
    }

    @Test
    void joinsKeysAndValuesOnLinesOfTheirOwnWhenAlignedPairsFit() {
        String text = """
            class T {
                Object m = Map.of(
                    "one",
                        1,
                    "eleven",
                        11
                );
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "one",     1,
                    "eleven", 11
                );
            }
            """);
    }

    @Test
    void indentsAValueOnALineOfItsOwnOneUnitDeeperThanItsKey() {
        String text = """
            class T {
                Object m = Map.of(
                    "source-level",
                    "a Java release number, or 0",
                    "encoding",
                            "a JVM charset name"
                );
            }
            """;

        List<Finding> findings = check(text, NARROW);
        assertThat(findings).extracting(Finding::rule).containsExactly(Blocks.BLOCK, Blocks.BLOCK);
        assertThat(findings.get(0).message()).contains("one unit deeper than its key, 12 columns");
        assertThat(repair(text, NARROW)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "source-level",
                        "a Java release number, or 0",
                    "encoding",
                        "a JVM charset name"
                );
            }
            """);
    }

    @Test
    void putsAKeyAndItsValueOnLinesOfTheirOwnWhenAValueSpansLines() {
        String text = """
            class T {
                Object m = Map.of(
                    "a", () -> {
                        return 1;
                    },
                    "bb", () -> 2
                );
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "a",
                        () -> {
                            return 1;
                        },
                    "bb",
                        () -> 2
                );
            }
            """);
    }

    @Test
    void keepsCommentsAndMovesACommaThatBeginsALine() {
        String text = """
            class T {
                Object m = Map.of(
                    // the basics
                    "one", 1, // first
                    "eleven", 11
                    , "hundred", 100 // last
                );
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    // the basics
                    "one",       1, // first
                    "eleven",   11,
                    "hundred", 100 // last
                );
            }
            """);
    }

    @Test
    void reportsWithoutRepairACommaThatACommentKeepsFromItsElement() {
        String text = """
            class T {
                Object m = Map.of(
                    "one", 1
                    // first
                    , "eleven", 11
                );
            }
            """;

        List<Finding> findings = check(text, Texts.BASE);
        assertThat(findings).extracting(Finding::rule).contains(KeyValuePairs.LAYOUT);

        assertThat(findings).filteredOn(finding -> finding.rule().equals(KeyValuePairs.LAYOUT))
        .allMatch(finding -> !finding.repairable());
    }

    @Test
    void breaksALongLineAfterPairsNotAfterKeys() {
        String text = """
            class T {
                Object m = Map.of("source-level", "a Java release number", "encoding", "a JVM charset name", "rules", "x");
            }
            """;

        assertThat(repair(text, Texts.BASE.toBuilder().maxLineLength(80).build())).isEqualTo("""
            class T {
                Object m = Map.of(
                    "source-level", "a Java release number",
                    "encoding",     "a JVM charset name",
                    "rules",        "x"
                );
            }
            """);
    }

    @Test
    void measuresTheFloorOfALineWithItsValuesOneUnitDeeperThanTheirKeys() {
        String value = "\"a value that is quite long indeed\"";
        String text = "class T {\n    Object m = Map.of(\"key\", " + value + ");\n}\n";

        assertThat(LongLines.floors(Texts.layout(text))[1]).isEqualTo(12 + value.length());
    }

    @Test
    void putsTheOnlyPairOfAMapThatSpansLinesOnOneLine() {
        String text = """
            class T {
                Object m = Map.of("key",
                    1);
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    "key", 1
                );
            }
            """);
    }

    @Test
    void neverPacksTheNumbersOfAMap() {
        String text = """
            class T {
                Object m = Map.of(1, 2, 3, 4,
                    5, 6, 7, 8);
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object m = Map.of(
                    1, 2,
                    3, 4,
                    5, 6,
                    7, 8
                );
            }
            """);
    }

    @Test
    void recognizesMapFactoriesOfTheJdkAndOfLibraries() {
        String text = """
            class T {
                Object a = java.util.Map.of("one", 1,
                    "eleven", 11);
                Object b = ImmutableMap.<String, Integer>of("one", 1,
                    "eleven", 11);
                Object c = Maps.mutable.of("one", 1,
                    "eleven", 11);
                Object d = HashMap.of("one", 1,
                    "eleven", 11);
            }
            """;

        assertThat(rules(text, Texts.BASE)).filteredOn(KeyValuePairs.LAYOUT::equals).hasSize(4);
    }

    @Test
    void judgesOtherListsAndOddArgumentsAsPlainLists() {
        String text = """
            class T {
                Object a = Map.ofEntries(entry("one", 1),
                    entry("eleven", 11));
                Object b = List.of(one, 1,
                    eleven, 11);
                Object c = Map.of("one", 1,
                    "eleven");
            }
            """;

        assertThat(rules(text, Texts.BASE)).doesNotContain(KeyValuePairs.LAYOUT).contains(Lists.ELEMENT_LINE);
        assertThat(repair(text, Texts.BASE)).startsWith("""
            class T {
                Object a = Map.ofEntries(
                    entry("one", 1),
                    entry("eleven", 11)
                );
            """);
    }

    @Test
    void pairsTheElementsOfAnyListThatEndInLiteralKeys() {
        String text = """
            class T {
                Object a = List.of("one", 1,
                    "eleven", 11);

                Object b = new Object[] {'a', alpha, 'b',
                    beta};
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object a = List.of(
                    "one",     1,
                    "eleven", 11
                );

                Object b = new Object[] {
                    'a', alpha,
                    'b', beta,
                };
            }
            """);
    }

    @Test
    void laysOutTheElementsBeforeThePairsOnePerLine() {
        String text = """
            class T {
                String s = format(template, locale, "name", name,
                    "count", count);

                Object t = of("one", 1, 2, two, 3, three,
                    -4, four);
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                String s = format(
                    template,
                    locale,
                    "name",  name,
                    "count", count
                );

                Object t = of(
                    "one",
                    1,
                     2, two,
                     3, three,
                    -4, four
                );
            }
            """);
    }

    @Test
    void judgesListsOfLiteralsAllAlikeAndSinglePairsAsPlainLists() {
        String text = """
            class T {
                Object a = List.of("one", "two",
                    "three", "four");

                double[] b = {1, 2.5,
                    3, 4.5};

                Object c = run(alpha, beta, "key",
                    value);

                Object d = run("one", 1, alpha,
                    beta);

                Object e = run(source, 0, target,
                    0, length);

                Object f = run(null, false, false, false,
                    alpha);

                String[] g = {null, "a", null,
                    "b",};

                Object h = run(true, alpha, false,
                    beta);

                Object i = run(1, alpha, 2,
                    3);
            }
            """;

        assertThat(rules(text, Texts.BASE)).doesNotContain(KeyValuePairs.LAYOUT).contains(Lists.ELEMENT_LINE);
        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object a = List.of(
                    "one",
                    "two",
                    "three",
                    "four"
                );

                double[] b = {
                    1,
                    2.5,
                    3,
                    4.5,
                };

                Object c = run(
                    alpha,
                    beta,
                    "key",
                    value
                );

                Object d = run(
                    "one",
                    1,
                    alpha,
                    beta
                );

                Object e = run(
                    source,
                    0,
                    target,
                    0,
                    length
                );

                Object f = run(
                    null,
                    false,
                    false,
                    false,
                    alpha
                );

                String[] g = {
                    null,
                    "a",
                    null,
                    "b",
                };

                Object h = run(
                    true,
                    alpha,
                    false,
                    beta
                );

                Object i = run(
                    1,
                    alpha,
                    2,
                    3
                );
            }
            """);
    }

    @Test
    void pairsAPackedListThatEndsInLiteralKeys() {
        String text = """
            class T {
                Object[] table = {
                    "a", 1, "b", 2,
                    "c", 3, "d", 4,
                };
            }
            """;

        assertThat(repair(text, Texts.BASE)).isEqualTo("""
            class T {
                Object[] table = {
                    "a", 1,
                    "b", 2,
                    "c", 3,
                    "d", 4,
                };
            }
            """);
    }

    @Test
    void indentsKeysWithTabsAndAlignsValuesWithSpaces() {
        String text = "class T {\n\tObject m = Map.of(\"one\", 1,\n\t\t\"eleven\", 11);\n}\n";

        assertThat(repair(text, Texts.BASE.toBuilder().indent(Configuration.Indent.ofTab()).build()))
        .isEqualTo("class T {\n\tObject m = Map.of(\n\t\t\"one\",     1,\n\t\t\"eleven\", 11\n\t);\n}\n");
    }

    private static List<Finding> check(String text, Configuration config) {
        return new Engine(config, Rules.standard()).check(Texts.model(text));
    }

    private static List<String> rules(String text, Configuration config) {
        return check(text, config).stream().map(Finding::rule).toList();
    }

    private static String repair(String text, Configuration config) {
        Engine engine = new Engine(config, Rules.standard());
        String repaired = engine.repair(Texts.model(text)).model().text();
        assertThat(engine.repair(Texts.model(repaired)).model().text()).as("a second repair changes nothing").isEqualTo(
            repaired
        );
        return repaired;
    }
}
