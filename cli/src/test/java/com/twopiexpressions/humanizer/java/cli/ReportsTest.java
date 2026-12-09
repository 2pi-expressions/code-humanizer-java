// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReportsTest {

    @Test
    void reportsDeclinesAndRepairFailuresInBothOutputFormats() {
        Path root = Path.of("samples");
        Runner.Input invalid = new Runner.Input(root.resolve("Invalid.java"), root, "Invalid.java");
        Runner.Input untouched = new Runner.Input(root.resolve("Untouched.java"), root, "Untouched.java");
        Runner.Result result = new Runner.Result(
            Runner.Mode.REPAIR,
            120,
            List.of(
                new Runner.FileResult(invalid, "not valid UTF-8", null, null, false, Set.of(), List.of(), null),
                new Runner.FileResult(untouched, null, null, "pass did not settle", false, Set.of(), List.of(), "")
            )
        );

        assertThat(Reports.text(result, false, "run repair")).isEqualTo("""
            Invalid.java:1: error: not valid UTF-8
              note: skipped checking and repairing this file
            Untouched.java:1: error: [repair] repair failed, so the file is unchanged: pass did not settle
              note: this is a defect of the 2pi Code Humanizer; please report it with the file
            2 errors
            2pih4j repair: 2 files, maximum line length 120, 0 repaired, 0 findings left, 1 not read, 1 failed.
            """);
        assertThat(Reports.json(result).lines()).containsExactly(
            "{\"type\":\"declined\",\"file\":\"Invalid.java\",\"reason\":\"not valid UTF-8\"}",
            "{\"type\":\"failed\",\"file\":\"Untouched.java\",\"reason\":\"pass did not settle\"}",

            "{\"type\":\"summary\",\"mode\":\"repair\",\"files\":2,\"maxLineLength\":120,\"repaired\":0,"
            + "\"findings\":0,\"repairable\":0,\"declined\":1,\"failed\":1}"
        );
    }

    @Test
    void explainsAnInternalParserDeclineAndPreservesItsDetail() {
        Path root = Path.of("samples");
        var input = new Runner.Input(root.resolve("Sample.java"), root, "Sample.java");
        String detail = "layer defect: gap grammar: SAMPLE";
        var diagnostic = new Outcome.Diagnostic(3, 1, null, detail);
        var file = new Runner.FileResult(input, detail, diagnostic, null, false, Set.of(), List.of(), null);
        var result = new Runner.Result(Runner.Mode.CHECK, 120, List.of(file));

        assertThat(Reports.text(result, false, "run repair")).contains(
            "Sample.java:3: error: Code Humanizer could not read this Java construct. Please report this as a bug.",
            "detail: " + detail
        );
        assertThat(Reports.json(result)).contains(detail);
    }

    @Test
    void namesTheCommandThatRanInTheSummary() {
        for (Runner.Mode mode : Runner.Mode.values()) {
            Runner.Result result = new Runner.Result(mode, 100, List.of());
            String name = mode.name().toLowerCase(java.util.Locale.ROOT);

            assertThat(Reports.summary(result)).startsWith("2pih4j " + name + ": 0 files, maximum line length 100");
            assertThat(Reports.json(result)).contains("\"mode\":\"" + name + "\"");
        }
    }

    @Test
    void quotesReportTextWithMixedControlCharactersOnOneJsonLine() {
        assertThat(Reports.quote("A\t\"\n\r\\\b\f\u0001é")).isEqualTo(
            "\"A\\t\\\"\\n\\r\\\\\\u0008\\u000c\\u0001é\""
        );
    }

    @Test
    void reportsPositionsWithoutSourceExcerptsAndListsAllRepairs() {
        Path root = Path.of("samples");
        Runner.Input invalid = new Runner.Input(root.resolve("Invalid.java"), root);
        Runner.Input repaired = new Runner.Input(root.resolve("Repaired.java"), root);
        var diagnostic = new Outcome.Diagnostic(3, 5, null, "incomplete declaration");
        var finding = new Finding("line-length", 5, 6, 2, 4, "line is too long", false);
        var rules = new LinkedHashSet<>(List.of("block-indentation", "operator-spacing"));
        var result = new Runner.Result(
            Runner.Mode.REPAIR,
            80,
            List.of(
                new Runner.FileResult(invalid, "javac declined", diagnostic, null, false, Set.of(), List.of(), null),
                new Runner.FileResult(repaired, null, null, null, true, rules, List.of(finding), null)
            )
        );

        assertThat(Reports.text(result, true, "run repair")).startsWith("""
            Invalid.java:3: error: incomplete declaration
            Repaired.java:2: warning: [line-length] line is too long
            1 error
            1 warning
            """);
        assertThat(Reports.json(result).lines().limit(2)).containsExactly(
            "{\"type\":\"declined\",\"file\":\"Invalid.java\",\"reason\":\"javac declined\",\"line\":3,\"column\":5}",
            "{\"type\":\"repaired\",\"file\":\"Repaired.java\",\"rules\":[\"block-indentation\",\"operator-spacing\"]}"
        );
        assertThat(Reports.caret("\tname", 12)).isEqualTo("\t    ^");
    }
}
