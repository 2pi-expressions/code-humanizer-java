// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.compare;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class CheckerComparisonTest {

    private static final RuleMap RULES = RuleMap.parse(List.of("ReferenceA new-a", "ReferenceB unmigrated"));
    private static final LineText LINES = lines("one\n  two  \nthree\n");

    @Test
    void returnsAnEmptyLineForFindingsOutsideTheSource() {
        LineText source = lines("    class Delivery {\r\n    }\n");
        assertThat(source.line(0)).isEmpty();
        assertThat(source.line(1)).isEqualTo("class Delivery {");
        assertThat(source.line(2)).isEqualTo("}");
        assertThat(source.line(3)).isEmpty();
        assertThat(source.line(Integer.MAX_VALUE)).isEmpty();
    }

    @Test
    void matchingFindingsAgree() {
        assertThat(
            CheckerComparison.agreement(List.of(f("ReferenceA", 2, 3)), List.of(f("new-a", 2, 3)), RULES, LINES)
        ).isEmpty();
    }

    @Test
    void reportsColumnAndPresenceDifferencesForMappedRulesOnly() {
        List<Discrepancy> discrepancies = CheckerComparison.agreement(
            List.of(f("ReferenceA", 1, 1), f("ReferenceA", 2, 1), f("ReferenceB", 3, 1)),
            List.of(f("new-a", 2, 5), f("new-a", 3, 1), f("unrelated", 3, 1)),
            RULES,
            LINES
        );

        assertThat(discrepancies)
        .extracting(Discrepancy::kind, Discrepancy::rule, Discrepancy::line, Discrepancy::lineText)
        .containsExactly(
            tuple(Discrepancy.Kind.REFERENCE_ONLY, "ReferenceA", 1, "one"),
            tuple(Discrepancy.Kind.COLUMN_DIFFERS, "new-a", 2, "two"),
            tuple(Discrepancy.Kind.NEW_ONLY, "new-a", 3, "three")
        );
    }

    @Test
    void outputFindingsMatchInputFindingsByLineText() {
        LineText before = lines("a\nimport x.*;\n");
        LineText after = lines("import x.*;\na\nb\n");
        List<Finding> output = List.of(f("Star", 1, 1), f("Other", 3, 1));

        assertThat(CheckerComparison.newInOutput(List.of(f("Star", 2, 1)), before, output, after))
        .extracting(Discrepancy::kind, Discrepancy::rule, Discrepancy::lineText)
        .containsExactly(tuple(Discrepancy.Kind.REFERENCE_NEW_IN_OUTPUT, "Other", "b"));

        assertThat(
            CheckerComparison.repaired(List.of(f("Star", 2, 1), f("Gone", 1, 1)), before, output, after)
        ).isEqualTo(
            1
        );
    }

    private static Finding f(String rule, int line, int column) {
        return new Finding(rule, line, column, "message", false);
    }

    private static LineText lines(String text) {
        return LineText.of(text.getBytes(StandardCharsets.UTF_8));
    }
}
