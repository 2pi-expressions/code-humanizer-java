// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ProseTrainingTest {

    @Test
    void recognizesACommandWordUsedAsAProseVerb() {
        assertThat(Prose.looksLikeProse("Keep the summary brief: echo the main point in your last sentence.")).isTrue();
    }

    @Test
    void findsMultipleUrlsAndKeepsOnlyBalancedDelimiters() {
        String linked = "See (https://example.org/wiki/Entry_(software)) or www.example.org/help.";
        var links = ReflowUrls.find(linked);

        assertThat(links).extracting(link -> linked.substring(link.start(), link.end()))
        .containsExactly("https://example.org/wiki/Entry_(software)", "www.example.org/help");

        assertThat(ReflowUrls.without(linked, links)).isEqualTo("See ( ) or  .");
    }

    @Test
    void reproducesTheFittedCoefficientsAndChecksTheHeldOutExamples() throws Exception {
        var directory = Path.of(System.getProperty("humanizer.repoRoot"), "docs/specs/string-reflow");
        var examples = ProseTraining.read(directory);
        double[] fitted = ProseTraining.fit(examples);

        assertThat(ProseModel.COEFFICIENTS).hasSameSizeAs(fitted);
        for (Prose.Signal signal : Prose.Signal.values()) {
            int index = signal.ordinal();
            assertThat(ProseModel.COEFFICIENTS[index]).as(signal.name()).isCloseTo(fitted[index], within(0.00000051));
        }
        var holdout = ProseTraining.evaluate(examples, ProseModel.COEFFICIENTS, true);
        assertThat(holdout.syntaxPreserved()).isPositive();
        assertThat(holdout.syntaxAccepted()).isZero();
        assertThat(holdout.proseAccepted()).isGreaterThan(holdout.prosePreserved() * 9);
        assertThat(Configuration.defaults().stringLiteralReflowMode()).isEqualTo(Configuration.LiteralReflow.AUTO);
    }
}
