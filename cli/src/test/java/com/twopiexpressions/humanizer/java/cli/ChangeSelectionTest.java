// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.ReadOptions;
import com.twopiexpressions.humanizer.java.syntax.Syntax;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChangeSelectionTest {

    @TempDir
    Path directory;

    @Test
    void comparesContentAfterInsertionsAndDeletions() {
        assertThat(ChangedLines.compare("a\r\nb\r\nc\r\nd\r\n", "a\nx\nc\ny\nd\n")).isEqualTo(lines(2, 4));
        assertThat(ChangedLines.compare("a\nb\nc\n", "a\rc\r")).isEqualTo(new BitSet());
        assertThat(ChangedLines.compare("a\nb\n", "a\nb")).isEqualTo(lines(2));
        assertThat(ChangedLines.compare("a\nb\n", "")).isEqualTo(new BitSet());
    }

    @Test
    void removesBlankAndDuplicateRuleNamesWithoutLosingOrder() {
        RunSettings settings = RunSettings.parse(
            Map.of(
                "rules",        "member-separation, , line-length,member-separation",
                "skip-rules",   "  , ",
                "source-level", " 23 ",
                "encoding",     " UTF-16LE "
            ),
            25
        );

        assertThat(settings.rules()).containsExactly("member-separation", "line-length");
        assertThat(settings.skipRules()).isEmpty();
        assertThat(settings.sourceLevel()).isEqualTo(23);
        assertThat(settings.encoding()).isEqualTo(StandardCharsets.UTF_16LE);
        assertThat(settings.formatting()).isEmpty();
    }

    @Test
    void keepsExistingSettingsClientsOnWholeFileSelection() {
        RunSettings wholeFile = new RunSettings(Map.of(), 21, StandardCharsets.UTF_8, Set.of(), Set.of());

        assertThat(wholeFile).isEqualTo(RunSettings.parse(Map.of(), 21));
        assertThat(new ChangeSelection(wholeFile.changes(), Path.of("."), List.of(), List.of()).partial()).isFalse();
    }

    @Test
    void discardsPrologueAndBlankLinesAndMeasuresContiguousRuns() {
        Layout layout = layout("/* license */\n\npackage p;\n\nclass T {\n    int a;\n\n    int b;\n}\n");

        assertThat(ChangedLines.measure(layout, lines(1, 6))).isEqualTo(new ChangedLines.Size(5, 1, List.of(1, 1, 2)));

        assertThat(ChangedLines.measure(layout("class T {}"), new BitSet()))
        .isEqualTo(new ChangedLines.Size(1, 0, List.of(1)));

        assertThat(ChangedLines.measure(layout("class T {}"), lines(1)))
        .isEqualTo(new ChangedLines.Size(1, 1, List.of()));
    }

    @Test
    void combinesOnlyEnabledThresholdsAndUsesTheRequestedOperation() {
        Layout layout = layout("package p;\n\nclass T {\n    int a;\n\n    int b;\n}\n");
        BitSet changed = lines(4);
        Map<String, String> limits = Map.of(
            "full-change-percent", "75", "full-unchanged-max", "2", "full-unchanged-percentile-max", "0"
        );

        assertThat(selection(limits).scope(layout, changed, Runner.Mode.REPAIR)).isNull();

        assertThat(selection(with(limits, "full-trigger", "and")).scope(layout, changed, Runner.Mode.REPAIR))
        .isNotNull();

        assertThat(selection(with(limits, "full-on", "format")).scope(layout, changed, Runner.Mode.REPAIR)).isNotNull();
        assertThat(selection(with(limits, "full-on", "format")).scope(layout, changed, Runner.Mode.FORMAT)).isNull();
        assertThat(selection(Map.of(
            "full-change-percent", "100", "full-unchanged-max", "0", "full-unchanged-percentile-max", "0"
        )).scope(layout, changed, Runner.Mode.REPAIR)).isNotNull();
    }

    @Test
    void percentileCanPromoteDespiteALongerUnchangedRun() {
        Layout layout = layout("class T {\n\n    int a;\n\n    int b;\n\n    int c;\n    int d;\n    int e;\n}\n");
        BitSet changed = lines(3);
        Map<String, String> limits = Map.of(
            "full-change-percent", "100", "full-unchanged-max", "0", "full-unchanged-percentile-max", "1"
        );
        assertThat(
            selection(with(limits, "full-unchanged-percentile", "50"))
            .scope(layout, changed, Runner.Mode.REPAIR)
        ).isNull();
        assertThat(selection(limits).scope(layout, changed, Runner.Mode.REPAIR)).isNotNull();
    }

    @Test
    void validatesSeparateComparisonAndRangeSelections() {
        Path before = Path.of("Before.java");
        Path after = Path.of("After.java");
        var pair = new ChangeSelection.Pair(before, after);

        assertThatThrownBy(() -> new ChangeSelection(Map.of(), directory, List.of("After.java:1"), List.of(pair)))
        .hasMessage("Choose either --lines or --compare");

        assertThatThrownBy(() -> new ChangeSelection(Map.of(), directory, List.of("After.java"), List.of()))
        .hasMessageContaining("--lines takes");

        assertThatThrownBy(() -> new ChangeSelection(Map.of(), directory, List.of("After.java:1-2-3"), List.of()))
        .hasMessage("Invalid line range 1-2-3");

        assertThatThrownBy(() -> new ChangeSelection(Map.of(), directory, List.of("After.java:0"), List.of()))
        .hasMessageStartingWith("line must be between");

        assertThatThrownBy(() -> new ChangeSelection(Map.of(), directory, List.of(), List.of(pair, pair)))
        .hasMessageContaining("one pair per file");

        assertThatThrownBy(() -> new ChangeSelection(
            Map.of(), directory, List.of(), List.of(pair, new ChangeSelection.Pair(after, before))
        )).hasMessage("A baseline file cannot also be an after file in the same run");
        assertThatThrownBy(() -> selection(Map.of("spillover", "wide"))).hasMessage("spillover takes strict, minimal");

        assertThatThrownBy(() -> selection(Map.of("full-change-percent", "many")))
        .hasMessage("full-change-percent must be between 0 and 100: many");

        var range = new ChangeSelection(Map.of(), directory, List.of("After.java:1"), List.of());
        assertThatThrownBy(() -> range.validateInputs(List.of())).hasMessageContaining("Line range is outside");
        var comparison = new ChangeSelection(Map.of(), directory, List.of(), List.of(pair));
        assertThatThrownBy(() -> comparison.validateInputs(List.of())).hasMessageContaining("Compared file is outside");
    }

    @Test
    void validatesTheRootsOfARealTreeComparison() throws IOException {
        Path before = directory.resolve("before");
        var comparison = new ChangeSelection(Map.of("before-tree", "before"), directory, List.of(), List.of());
        assertThatThrownBy(() -> comparison.validateInputs(List.of())).hasMessageContaining(
            "No such baseline directory"
        );
        assertThat(comparison.overlapsBaselineTree(before.resolve("out"))).isFalse();
        Files.createDirectory(before);

        Path firstRoot = directory.resolve("first");
        Path secondRoot = directory.resolve("second");
        var first = new Runner.Input(firstRoot.resolve("A.java"), firstRoot);
        var second = new Runner.Input(secondRoot.resolve("B.java"), secondRoot);

        assertThatThrownBy(() -> comparison.validateInputs(List.of(first, second)))
        .hasMessage("--before-tree compares one after source tree");

        comparison.validateInputs(List.of(first));
        assertThat(comparison.baselineFile(first)).isEqualTo(before.resolve("A.java"));
        assertThat(comparison.overlapsBaselineTree(before.resolve("out"))).isTrue();
        assertThat(comparison.overlapsBaselineTree(firstRoot)).isFalse();
    }

    @Test
    void appliesPromotionRulesToEmptyAndEntirelyChangedInputs() {
        var percentOnly = selection(Map.of(
            "full-change-percent", "0", "full-unchanged-max", "0", "full-unchanged-percentile-max", "0"
        ));
        assertThat(percentOnly.scope(layout(""), lines(1), Runner.Mode.REPAIR)).isNotNull();

        var all = selection(Map.of("full-trigger", "and", "full-unchanged-max", "1"));
        Layout file = layout("class T {\n    int value;\n}\n");
        assertThat(all.scope(file, lines(1, 2, 3), Runner.Mode.REPAIR)).isNull();
        assertThat(all.scope(file, lines(3), Runner.Mode.REPAIR)).isNotNull();
    }

    @Test
    void retainsTheSourceDiagnosticForMalformedBytesInPartialMode() throws IOException {
        Path selected = directory.resolve("Selected.java");
        Path baseline = Files.writeString(directory.resolve("Before.java"), "class Selected {}\n");
        var input = new Runner.Input(selected, directory);
        var unrelated = new Runner.Input(directory.resolve("Other.java"), directory);
        var ranges = new ChangeSelection(Map.of(), directory, List.of("Selected.java:1"), List.of());
        var compared = new ChangeSelection(
            Map.of(), directory, List.of(), List.of(new ChangeSelection.Pair(baseline, selected))
        );
        byte[] malformed = { (byte) 0xff };

        assertThat(ranges.changed(unrelated, malformed, StandardCharsets.UTF_8)).isEqualTo(new BitSet());
        assertThat(ranges.changed(input, malformed, StandardCharsets.UTF_8)).isEqualTo(lines(1));
        assertThat(compared.changed(input, malformed, StandardCharsets.UTF_8)).isEqualTo(lines(1));

        Files.write(baseline, malformed);
        assertThatThrownBy(() -> compared.changed(
            input, "class Selected {}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8
        )).isInstanceOf(IOException.class).hasMessageContainingAll("Cannot decode baseline", "Selected.java", "UTF-8");
    }

    private static ChangeSelection selection(Map<String, String> settings) {
        return new ChangeSelection(settings, Path.of("."), List.of(), List.of());
    }

    private static Map<String, String> with(Map<String, String> settings, String key, String value) {
        Map<String, String> result = new java.util.HashMap<>(settings);
        result.put(key, value);
        return result;
    }

    private static BitSet lines(int... numbers) {
        BitSet result = new BitSet();
        for (int number : numbers) {
            result.set(number);
        }
        return result;
    }

    private static Layout layout(String text) {
        Outcome.Read read = (Outcome.Read) Syntax.read(text.getBytes(StandardCharsets.UTF_8), ReadOptions.of("T.java"));
        return new Layout(read.model(), Configuration.defaults().resolved(120));
    }
}
