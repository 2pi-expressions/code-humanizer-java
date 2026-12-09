// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The result of a repair.
 *
 * @param model the repaired file
 * @param passes the passes made, in order; empty when nothing was repaired
 * @param remaining the findings that remain, which repair cannot fix
 */
public record RepairResult(SourceModel model, List<Pass> passes, List<Finding> remaining) {

    /**
     * One pass: the edits of one rule, at offsets of the text before the pass.
     *
     * @param rule the rule's identifier
     * @param edits the edits applied
     */
    public record Pass(String rule, List<Edit> edits) {

        /**
         * Copies the edits.
         */
        public Pass {
            Objects.requireNonNull(rule, "rule");
            edits = List.copyOf(edits);
        }
    }

    /**
     * Checks the components and copies the lists.
     */
    public RepairResult {
        Objects.requireNonNull(model, "model");
        passes = List.copyOf(passes);
        remaining = List.copyOf(remaining);
    }

    /**
     * Whether repair changed the file.
     *
     * @return whether any pass was made
     */
    public boolean changed() {
        return !passes.isEmpty();
    }

    /**
     * The rules that repaired something.
     *
     * @return their identifiers, in the order of their first pass
     */
    public Set<String> repairedRules() {
        Set<String> rules = new LinkedHashSet<>();
        for (Pass pass : passes) {
            rules.add(pass.rule());
        }
        return rules;
    }
}
