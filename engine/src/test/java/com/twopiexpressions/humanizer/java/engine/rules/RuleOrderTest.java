// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.source.tree.Tree;
import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.RepairResult;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Exercises the same production rules under test-only selections and orders.
 */
class RuleOrderTest {

    private static final Path FIXTURES = (
        Path.of(System.getProperty("humanizer.repoRoot"))
        .resolve("engine/src/test/fixtures/rule-order")
    );

    @Test
    void tagLayoutSafelySkipsUnshapedDocumentationUntilShapeRuns() throws IOException {
        Configuration config = (
            Texts.BASE.toBuilder()
            .javadocBlockTagLayout(Configuration.JavadocBlockTagLayout.EXPANDED).build()
        );
        String file = "Measurement.java";
        var model = Texts.model(fixture("javadoc", "input", file), file);
        Rule shape = rule(Javadoc.SHAPE);
        Rule tags = rule(Javadoc.BLOCK_TAG_LAYOUT);

        RepairResult tagsOnly = new Engine(config, List.of(tags)).repair(model);
        assertThat(tagsOnly.model().text()).isEqualTo(model.text());
        assertThat(tagsOnly.passes()).isEmpty();
        assertThat(tagsOnly.remaining()).isEmpty();

        String expected = fixture("javadoc", "expected", file);
        for (var order : List.of(List.of(shape, tags), List.of(tags, shape))) {
            Engine engine = new Engine(config, order);
            RepairResult result = engine.repair(model);
            assertThat(result.model().text()).isEqualTo(expected);
            assertThat(result.repairedRules()).containsExactly(Javadoc.SHAPE, Javadoc.BLOCK_TAG_LAYOUT);
            assertSettled(engine, result);
        }
    }

    @Test
    void listLayoutNormallyRemovesTheNeedForWidthRepair() throws IOException {
        Configuration config = Texts.BASE.toBuilder().maxLineLength(45).build();
        String file = "DeliveryRegions.java";
        var model = Texts.model(fixture("list-width", "input", file), file);
        Rule elements = rule(Lists.ELEMENT_LINE);
        Rule width = rule(LongLines.LENGTH);

        Engine widthOnly = new Engine(config, List.of(width));
        RepairResult isolated = widthOnly.repair(model);
        assertThat(isolated.model().text()).isEqualTo(fixture("list-width", "width-only", file));
        assertThat(isolated.repairedRules()).containsExactly(LongLines.LENGTH);
        assertThat(isolated.remaining()).singleElement().satisfies(finding -> {
            assertThat(finding.rule()).isEqualTo(LongLines.LENGTH);
            assertThat(finding.line()).isEqualTo(6);
            assertThat(finding.message()).isEqualTo("The line is 51 columns long; the maximum is 45");
            assertThat(finding.repairable()).isFalse();
        });
        RepairResult repeated = widthOnly.repair(isolated.model());
        assertThat(repeated.passes()).isEmpty();
        assertThat(repeated.remaining()).isEqualTo(isolated.remaining());

        String expected = fixture("list-width", "expected", file);
        Engine standardOrder = new Engine(config, List.of(elements, width));
        RepairResult standard = standardOrder.repair(model);
        assertThat(standard.model().text()).isEqualTo(expected);
        assertThat(standard.repairedRules()).containsExactly(Lists.ELEMENT_LINE);
        assertSettled(standardOrder, standard);

        Engine lengthFirst = new Engine(config, List.of(width, elements));
        RepairResult reordered = lengthFirst.repair(model);
        assertThat(reordered.model().text()).isEqualTo(expected);
        assertThat(reordered.repairedRules()).containsExactly(LongLines.LENGTH, Lists.ELEMENT_LINE);
        assertSettled(lengthFirst, reordered);
    }

    @Test
    void independentImportCommentAndLiteralRulesSettleInEveryOrder() throws IOException {
        String file = "Registration.java";
        var model = Texts.model(fixture("independent", "input", file), file);
        String expected = fixture("independent", "expected", file);
        Rule imports = rule(Declarations.IMPORT_ORDER);
        Rule comments = rule(Whitespace.LINE_COMMENT);
        Rule suffixes = rule(Contents.LONG_SUFFIX);
        var orders = List.of(
            List.of(imports, comments, suffixes),
            List.of(imports, suffixes, comments),
            List.of(comments, imports, suffixes),
            List.of(comments, suffixes, imports),
            List.of(suffixes, imports, comments),
            List.of(suffixes, comments, imports)
        );
        for (var order : orders) {
            Engine engine = new Engine(Texts.BASE, order);
            RepairResult result = engine.repair(model);
            assertThat(result.model().text()).isEqualTo(expected);
            assertThat(result.repairedRules()).containsExactlyElementsOf(order.stream().map(Rule::id).toList());
            assertSettled(engine, result);
        }
    }

    @Test
    void joinsEnumInitializerOpenersOnlyWhenTheirClosersAreOnSeparateLines() throws IOException {
        String file = "EnumInitializers.java";
        String topic = "enum-initializer-closers";
        var model = Texts.model(fixture(topic, "input", file), file);
        Configuration config = Texts.BASE.withOpeningBraceOwnLine(Configuration.OwnLine.AVOIDED);
        Engine delimiters = new Engine(config, List.of(rule(Continuations.DELIMITER)));
        RepairResult repaired = delimiters.repair(model);
        assertThat(repaired.model().text()).isEqualTo(fixture(topic, "expected", file));
        assertThat(repaired.repairedRules()).containsExactly(Continuations.DELIMITER);
        assertSettled(delimiters, repaired);
    }

    @Test
    void rejectsASpanThatStartsInsideAPairAndEndsBeyondItsCloser() throws IOException {
        String file = "DelimiterBoundaries.java";
        String topic = "delimiter-boundaries";
        var model = Texts.model(fixture(topic, "input", file), file);
        Layout layout = new Layout(model, Texts.BASE);
        Layout.Block outer = (
            layout.blocks().stream().filter(
                block -> block.open().value().equals("{") && block.open().owner().kind() == Tree.Kind.NEW_ARRAY
            ).findFirst().orElseThrow()
        );

        // A new tree's start alone cannot place it inside an existing pair.
        var extended = Texts.model(fixture(topic, "extended", file), file);
        var crossing = (
            extended.tokens().stream().filter(token -> token.value().equals("new")).findFirst().orElseThrow().owner()
        );

        assertThat(crossing.start()).isGreaterThan(outer.open().start()).isLessThan(outer.close().start());
        assertThat(crossing.end()).isGreaterThan(outer.close().start());
        assertThat(Structure.inside(crossing, outer)).isFalse();
    }

    private static void assertSettled(Engine engine, RepairResult result) {
        assertThat(result.remaining()).isEmpty();
        RepairResult repeated = engine.repair(result.model());
        assertThat(repeated.passes()).isEmpty();
        assertThat(repeated.remaining()).isEmpty();
    }

    private static Rule rule(String id) {
        return Rules.standard().stream().filter(rule -> rule.id().equals(id)).findFirst().orElseThrow();
    }

    private static String fixture(String topic, String side, String name) throws IOException {
        return Files.readString(FIXTURES.resolve(topic).resolve(side).resolve(name));
    }
}
