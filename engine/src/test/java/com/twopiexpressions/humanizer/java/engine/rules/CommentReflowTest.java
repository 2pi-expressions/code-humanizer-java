// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Explanations;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Checks comment reflow through the line-length rule on the sample inputs: the rewrapped text, the reason each kept
 * line names, and the explanation its finding shows.
 */
class CommentReflowTest {

    private static final Path SAMPLES = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");

    private static final Configuration WIDTH = Texts.BASE.toBuilder().maxLineLength(64).build();

    @Test
    void rewrapsThePlainSampleAsItsExpectedOutput() throws IOException {
        String input = Files.readString(SAMPLES.resolve("input/comment-reflow-plain/PlainComments.java"));
        String expected = Files.readString(SAMPLES.resolve("expected/comment-reflow-plain/PlainComments.java"));

        String repaired = Texts.repair(input, WIDTH, LongLines.rules());

        assertThat(repaired).isEqualTo(expected);
        assertThat(Texts.repair(repaired, WIDTH, LongLines.rules())).isEqualTo(repaired);
    }

    @Test
    void namesWhyEachKeptLineStaysAndExplainsWhatToDoInstead() throws IOException {
        String input = Files.readString(SAMPLES.resolve("input/comment-reflow-plain/PlainComments.java"));

        List<Finding> findings = Texts.check(input, WIDTH, LongLines.rules().get(0));
        Map<Integer, String> topics = findings.stream().filter(finding -> !finding.repairable()).collect(
            Collectors.toMap(Finding::line, Finding::topic)
        );

        assertThat(topics).containsExactlyInAnyOrderEntriesOf(Map.of(
            24, "line-length.comment-commented-out-code",
            28, "line-length.comment-structure",
            32, "line-length.comment-directive",
            35, "line-length.comment-not-prose",
            38, "line-length.comment-escapes",
            41, "line-length.comment-margin"
        ));
        assertThat(findings).filteredOn(Finding::repairable).hasSize(4).allSatisfy(finding -> {
            assertThat(finding.message()).endsWith("; its comment text can be rewrapped between words");
            assertThat(finding.topic()).isNull();
        });
        Finding kept = findings.stream().filter(finding -> finding.line() == 24).findFirst().orElseThrow();
        assertThat(kept.message()).endsWith("; comment text is not rewrapped: the comment reads as commented-out code");
        assertThat(Explanations.of(kept).fix()).startsWith("Delete the commented-out code").isNotEqualTo(
            Explanations.of(LongLines.LENGTH).fix()
        );
        assertThat(Explanations.of(kept).rationale()).isEqualTo(Explanations.of(LongLines.LENGTH).rationale());
        assertThat(kept.describe()).contains("Fix: Delete the commented-out code");
    }

    @Test
    void keepsEveryCommentWhenOffAndExplainsEachReason() throws IOException {
        String input = Files.readString(SAMPLES.resolve("input/comment-reflow-plain/PlainComments.java"));
        Configuration off = WIDTH.toBuilder().commentReflow(Configuration.CommentReflow.OFF).build();

        List<Finding> findings = Texts.check(input, off, LongLines.rules().get(0));

        assertThat(Texts.repair(input, off, LongLines.rules())).isEqualTo(input);
        assertThat(findings).isNotEmpty().allSatisfy(finding -> {
            assertThat(finding.repairable()).isFalse();
            assertThat(finding.topic()).isEqualTo("line-length.comment-off");
        });
        for (CommentReflow.Reason reason : CommentReflow.Reason.values()) {
            assertThat(Explanations.hasTopic(reason.topic())).as(reason.name()).isTrue();
        }
        Finding unknown = findings.get(0).withTopic("line-length.comment-unknown");
        assertThat(Explanations.of(unknown)).isEqualTo(Explanations.of(LongLines.LENGTH));
    }

    @Test
    void rewrapsPlainCommentsThatAreNotProseOnlyWhenOn() throws IOException {
        String input = Files.readString(SAMPLES.resolve("input/comment-reflow-plain/PlainComments.java"));
        String expected = Files.readString(SAMPLES.resolve("expected/comment-reflow-on/PlainComments.java"));
        Configuration on = WIDTH.toBuilder().commentReflow(Configuration.CommentReflow.ON).build();

        assertThat(Texts.repair(input, on, LongLines.rules())).isEqualTo(expected);
    }
}
