// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.harness;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.transform.RepairLoopException;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformer;
import com.twopiexpressions.humanizer.java.engine.RepairException;
import com.twopiexpressions.humanizer.java.engine.RepairResult;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import java.util.Optional;

/**
 * The transform {@code humanizer-repair}: repair with all standard rules, confined to the lines it reports.
 */
public final class HumanizerRepair implements Transformer {

    @Override
    public String id() {
        return "humanizer-repair";
    }

    @Override
    public Optional<String> pairedChecker() {
        return Optional.of(HumanizerChecker.ID);
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return switch (EngineSupport.read(unit)) {
            case Outcome.Declined declined -> TransformResult.unsupported(unit.bytes(), declined.reason());
            case Outcome.Read read -> {
                RepairResult result;
                try {
                    result = Rules.engine(EngineSupport.configuration(unit)).repair(read.model());
                } catch (RepairException e) {
                    if (e.kind().equals(RepairException.INVALID)) {
                        throw new IllegalStateException(e.getMessage(), e);
                    }
                    throw new RepairLoopException(
                        e.kind().equals(RepairException.CYCLE)
                        ? RepairLoopException.CYCLE
                        : RepairLoopException.DIVERGES,

                        e.getMessage()
                    );
                }
                if (!result.changed()) {
                    yield TransformResult.unchanged(unit.bytes());
                }
                yield TransformResult.repaired(
                    result.model().bytes(),
                    result.repairedRules(),
                    EngineSupport.regions(read.model().text(), result.passes())
                );
            }
        };
    }
}
