// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.compare;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.conformance.TestPaths;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleMapTest {

    @Test
    void mapsReferenceRules() {
        RuleMap map = RuleMap.parse(List.of("# comment", "A new-a # trailing", "B policy", "C unmigrated", ""));

        assertThat(map.target("A")).contains("new-a");
        assertThat(map.target("B")).isEmpty();
        assertThat(map.target("C")).isEmpty();
        assertThat(map.target("D")).isEmpty();
        assertThat(map.targets()).containsExactly("new-a");
        assertThat(map.mapping("B")).isEqualTo(RuleMap.POLICY);
        assertThat(map.mapping("D")).isEqualTo(RuleMap.UNMIGRATED);
    }

    @Test
    void rejectsMalformedLines() {
        assertThatThrownBy(() -> RuleMap.parse(List.of("A"))).hasMessageStartingWith("Rule map line 1: ");
        assertThatThrownBy(() -> RuleMap.parse(List.of("A policy", "A unmigrated"))).hasMessage(
            "Rule map line 2: duplicate rule A"
        );
    }

    @Test
    void readsTheCheckedInRuleMap() throws IOException {
        RuleMap map = RuleMap.read(TestPaths.repoRoot().resolve("conformance/rule-map.txt"));

        assertThat(map.rules()).isEmpty();
    }
}
