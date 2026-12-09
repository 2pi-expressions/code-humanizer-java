// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.harness;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.check.Checker;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.engine.Rules;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import java.util.ArrayList;
import java.util.List;

/**
 * The checker {@value #ID}: the findings of all standard rules, each under its rule's identifier.
 */
public final class HumanizerChecker implements Checker {

    /**
     * The checker's identifier.
     */
    public static final String ID = "humanizer";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public CheckResult check(SourceUnit unit) {
        return switch (EngineSupport.read(unit)) {
            case Outcome.Declined declined -> CheckResult.unparsable(declined.reason());
            case Outcome.Read read -> {
                List<Finding> findings = new ArrayList<>();
                for (
                    com.twopiexpressions.humanizer.java.engine.Finding finding : Rules.engine(
                        EngineSupport.configuration(unit)
                    ).check(
                        read.model()
                    )
                ) {
                    findings.add(
                        new Finding(
                            finding.rule(), finding.line(), finding.column(), finding.message(), finding.repairable()
                        )
                    );
                }
                yield CheckResult.checked(findings);
            }
        };
    }
}
