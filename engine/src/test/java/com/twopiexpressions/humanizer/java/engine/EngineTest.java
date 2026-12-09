// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class EngineTest {

    /**
     * Reports every {@code int} and repairs it to {@code long}.
     */
    private static final Rule LONGS = rule(
        "longs",
        layout -> {
            List<Violation> violations = new ArrayList<>();
            for (Token token : layout.significant()) {
                if (token.value().equals("int")) {
                    violations.add(Violation.repairable(
                        layout,
                        "longs",
                        token.start(),
                        token.end(),
                        "int",
                        List.of(new Edit(token.start(), token.end(), "long"))
                    ));
                }
            }
            return violations;
        }
    );

    /**
     * Reports every {@code long} and repairs it to {@code int}, undoing {@link #LONGS}.
     */
    private static final Rule INTS = rule(
        "ints",
        layout -> {
            List<Violation> violations = new ArrayList<>();
            for (Token token : layout.significant()) {
                if (token.value().equals("long")) {
                    violations.add(Violation.repairable(
                        layout,
                        "ints",
                        token.start(),
                        token.end(),
                        "long",
                        List.of(new Edit(token.start(), token.end(), "int"))
                    ));
                }
            }
            return violations;
        }
    );

    @Test
    void explainsEveryStandardRule() {
        List<String> ids = new ArrayList<>(
            List.of("block-indentation", "closing-marker-indentation", "continuation-indentation")
        );
        for (Rule rule : Rules.standard()) {
            if (!rule.id().equals("indentation")) {
                ids.add(rule.id());
            }
        }

        assertThat(ids).allMatch(Explanations::has);

        assertThat(new Finding("long-suffix", 0, 1, 2, 3, "Long literals end with 'L'", true).describe())
        .isEqualTo(
                (
                    "2:3: long-suffix: Long literals end with 'L' (repair fixes this)\n" +
                    "    Why: A lower-case 'l' looks like the digit '1'.\n" +
                    "    Fix: Write the suffix of a long literal as 'L'."
                )
        );
    }

    @Test
    void rejectsInvalidFindingRangesAndInconsistentRepairPlans() {
        Layout layout = Texts.layout("class T { int value; }\n");
        int start = layout.text().indexOf("value");
        Finding blocked = layout.finding("member-separation", start, start + 5, "Keep the comment attached", false);
        Finding repairable = layout.finding("member-separation", start, start + 5, "Separate the member", true);

        assertThat(blocked.describe()).startsWith("1:15: member-separation: Keep the comment attached\n")
        .contains("Why:", "Fix:").doesNotContain("repair fixes this");

        assertThatThrownBy(() -> layout.finding("member-separation", 2, 1, "Invalid range", false))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid range 2-1");

        assertThatThrownBy(() -> new Finding("member-separation", -1, 3, 1, 1, "Invalid range", false))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("Invalid range -1-3");

        assertThatThrownBy(() -> new Violation(blocked, List.of(Edit.insert(start, "\n"))))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("A violation is repairable exactly when it has edits");

        assertThatThrownBy(() -> new Violation(repairable, List.of()))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("A violation is repairable exactly when it has edits");
    }

    @Test
    void reportsAFindingWhoseRepairWouldChangeARegionLeftUnformattedAsNotRepairable() {
        Rule before = rule(
            "before",
            layout -> {
                List<Violation> violations = new ArrayList<>();
                for (Token token : layout.significant()) {
                    if (token.value().equals("int") && layout.lineOf(token).number() == 5) {
                        violations.add(Violation.repairable(
                            layout,
                            "before",
                            token.start(),
                            token.end(),
                            "before",
                            List.of(Edit.insert(layout.line(4).start(), "x"))
                        ));
                    }
                }
                return violations;
            }
        );
        String text = "class T {\n    // @formatter:off\n    int b;\n    // @formatter:on\n    int c;\n}\n";

        Engine engine = new Engine(Texts.BASE, List.of(before));
        var model = Texts.model(text);
        assertThat(engine.check(model)).extracting(
            Finding::repairable
        ).containsExactly(
            false
        );
        BitSet selected = new BitSet();
        selected.set(5);
        RepairScope scope = new RepairScope(selected, RepairScope.Spillover.STRICT);
        assertThat(engine.check(model, scope)).singleElement().satisfies(finding -> {
            assertThat(finding.repairable()).isFalse();
            assertThat(finding.message()).isEqualTo("before; its repair would change a region left unformatted");
        });
        RepairResult repaired = engine.repair(model);
        assertThat(repaired.model().text()).isEqualTo(text);
        assertThat(repaired.passes()).isEmpty();
    }

    @Test
    void leavesRegionsBetweenFormatterMarkersAlone() {
        String text = "class T {\n    int a;\n    // @formatter:off\n    int b;\n    // @formatter:on\n    int c;\n}\n";
        Engine engine = new Engine(Texts.BASE, List.of(LONGS));

        assertThat(engine.check(Texts.model(text))).extracting(Finding::line).containsExactly(2, 6);

        assertThat(engine.repair(Texts.model(text)).model().text())
        .isEqualTo("class T {\n    long a;\n    // @formatter:off\n    int b;\n    // @formatter:on\n    long c;\n}\n");
    }

    @Test
    void checksWithEveryRuleAndSortsTheFindings() {
        List<Finding> findings = new Engine(Texts.BASE, List.of(INTS, LONGS)).check(
            Texts.model("class T {\n    int a;\n    long b;\n}\n")
        );

        assertThat(findings).extracting(Finding::rule, Finding::line, Finding::column).containsExactly(
            org.assertj.core.api.Assertions.tuple("longs", 2, 5),
            org.assertj.core.api.Assertions.tuple("ints", 3, 5)
        );
    }

    @Test
    void repairsUntilNothingIsLeft() {
        RepairResult result = new Engine(Texts.BASE, List.of(LONGS)).repair(
            Texts.model("class T {\n    int a;\n    int b;\n}\n")
        );

        assertThat(result.model().text()).isEqualTo("class T {\n    long a;\n    long b;\n}\n");
        assertThat(result.passes()).hasSize(1);
        assertThat(result.repairedRules()).containsExactly("longs");
        assertThat(result.remaining()).isEmpty();
    }

    @Test
    void choosesTheRepairThatTouchesFewerOriginalOutsideLines() {
        String text = "class T {\n    int a=1;\n    int b=2;\n    int c=3;\n}\n";
        Rule expensive = alignAssignments("expensive", 3);
        Rule cheap = alignAssignments("cheap", 2);
        BitSet changed = new BitSet();
        changed.set(2);
        var model = Texts.model(text);
        for (List<Rule> order : List.of(List.of(expensive, cheap), List.of(cheap, expensive))) {
            Engine engine = new Engine(Texts.BASE, order);
            RepairResult result = engine.repair(model, new RepairScope(changed, RepairScope.Spillover.MINIMAL));

            assertThat(result.repairedRules()).containsExactly("cheap");
            assertThat(result.model().text()).isEqualTo(text.replace("a=", "a = ").replace("b=", "b = "));
            assertThat(result.remaining()).isEmpty();
        }

        List<Rule> rules = new ArrayList<>(List.of(cheap));
        Engine engine = new Engine(Texts.BASE, rules);
        rules.clear();
        assertThat(engine.config()).isSameAs(Texts.BASE);
        assertThat(engine.rules()).containsExactly(cheap);

        RepairScope strict = new RepairScope(changed, RepairScope.Spillover.STRICT);
        assertThat(engine.check(model, strict)).singleElement().satisfies(finding -> {
            assertThat(finding.repairable()).isFalse();
            assertThat(finding.message()).endsWith("its repair would change lines outside the selection");
        });
        assertThat(engine.repair(model, strict).model().text()).isEqualTo(text);

        RepairScope minimal = new RepairScope(changed, RepairScope.Spillover.MINIMAL);
        assertThat(engine.check(model, minimal)).singleElement().satisfies(finding -> {
            assertThat(finding.repairable()).isTrue();
            assertThat(finding.message()).isEqualTo("Align assignments");
        });
    }

    private static Rule alignAssignments(String id, int assignments) {
        return rule(
            id,
            layout -> {
                List<Token> equals = (
                    layout.significant().stream().filter(token -> token.value().equals("="))
                    .limit(assignments).toList()
                );
                Token first = equals.get(0);
                if (layout.text().charAt(first.start() - 1) == ' ') {
                    return List.of();
                }
                List<Edit> edits = new ArrayList<>();
                for (Token token : equals) {
                    edits.add(Edit.insert(token.start(), " "));
                    edits.add(Edit.insert(token.end(), " "));
                }
                return List.of(
                    Violation.repairable(layout, id, first.start(), first.end(), "Align assignments", edits)
                );
            }
        );
    }

    @Test
    void leavesOverlappingEditsForALaterPass() {
        Rule both = rule(
            "both",
            layout -> {
                Token name = layout.significant().stream().filter(
                    token -> token.value().equals("a")
                ).findFirst().orElse(
                    null
                );
                if (name == null) {
                    return List.of();
                }
                return List.of(
                    Violation.repairable(
                        layout,
                        "both",
                        name.start(),
                        name.end(),
                        "first",
                        List.of(new Edit(name.start(), name.end(), "b"))
                    ),
                    Violation.repairable(
                        layout,
                        "both",
                        name.start(),
                        name.end(),
                        "second",
                        List.of(new Edit(name.start(), name.end(), "c"))
                    )
                );
            }
        );

        RepairResult result = new Engine(Texts.BASE, List.of(both)).repair(Texts.model("class T {\n    int a;\n}\n"));

        assertThat(result.model().text()).isEqualTo("class T {\n    int b;\n}\n");
        assertThat(result.passes()).hasSize(1);
    }

    @Test
    void reportsAReturnToTheOriginalSourceAsACycle() {
        Engine engine = new Engine(Texts.BASE, List.of(LONGS, INTS));

        assertThatThrownBy(() -> engine.repair(Texts.model("class T {\n    int a;\n}\n")))
        .isInstanceOfSatisfying(
            RepairException.class,
            failure -> {
                assertThat(failure.kind()).isEqualTo(RepairException.CYCLE);
                assertThat(failure).hasMessageContaining("returned to the text after pass 0");
            }
        );
    }

    @Test
    void stopsDistinctButNonconvergingRepairsAtThePassLimit() {
        Rule increments = rule(
            "increments",
            layout -> {
                Token value = (
                    layout.significant().stream().filter(token -> token.kind() == TokenKind.LITERAL)
                    .findFirst().orElseThrow()
                );
                Edit edit = new Edit(value.start(), value.end(), Integer.toString(Integer.parseInt(value.value()) + 1));
                return List.of(
                    Violation.repairable(layout, "increments", value.start(), value.end(), "increment", List.of(edit))
                );
            }
        );
        Engine engine = new Engine(Texts.BASE, List.of(increments));
        var source = Texts.model("class T { int count = 0; }\n");

        assertThatThrownBy(() -> engine.repair(source)).isInstanceOfSatisfying(
            RepairException.class,
            failure -> {
                assertThat(failure.kind()).isEqualTo(RepairException.DIVERGES);
                assertThat(failure).hasMessageContainingAll("pass " + (Engine.MAXIMUM_PASSES + 1), "increments");
            }
        );
        assertThat(source.text()).isEqualTo("class T { int count = 0; }\n");
    }

    @Test
    void protectsAnUnclosedRegionThroughEofAndKeepsTheClosingBoundaryExclusive() {
        String text = "class T {\r\n    int open;\r    // @formatter:off\r\n    int kept;\r}";
        Layout layout = Texts.layout(text);
        List<int[]> ranges = Engine.unformatted(layout);
        int start = text.indexOf("    // @formatter:off");

        assertThat(ranges).containsExactly(new int[] { start, text.length() });
        assertThat(Engine.touches(ranges, start, start)).isTrue();
        assertThat(Engine.touches(ranges, start - 1, start)).isFalse();
        assertThat(Engine.touches(ranges, start - 1, start + 1)).isTrue();
        assertThat(Engine.touches(ranges, text.length(), text.length())).isFalse();
    }

    @Test
    void reportsARepairThatMakesTheFileInvalid() {
        Rule breaking = rule(
            "breaking",
            layout -> {
                Token semicolon = layout.significant().stream().filter(
                    token -> token.value().equals(";")
                ).findFirst().orElse(
                    null
                );
                return semicolon == null ? List.of() : List.of(Violation.repairable(
                    layout,
                    "breaking",
                    semicolon.start(),
                    semicolon.end(),
                    "x",
                    List.of(new Edit(semicolon.start(), semicolon.end(), ""))
                ));
            }
        );

        assertThatThrownBy(
            () -> new Engine(Texts.BASE, List.of(breaking)).repair(Texts.model("class T {\n    int a;\n}\n"))
        )
        .isInstanceOf(RepairException.class)
        .extracting(e -> ((RepairException) e).kind()).isEqualTo(RepairException.INVALID);
    }

    private static Rule rule(String id, java.util.function.Function<Layout, List<Violation>> check) {
        return new Rule() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return check.apply(layout);
            }
        };
    }
}
