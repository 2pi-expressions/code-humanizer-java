// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

import com.twopiexpressions.humanizer.java.conformance.check.CheckResult;
import com.twopiexpressions.humanizer.java.conformance.check.Checker;
import com.twopiexpressions.humanizer.java.conformance.check.Finding;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import java.util.ArrayList;
import java.util.List;

/**
 * The checker of rule {@code multiline-body-braces}, at the first line and column of each body.
 */
public final class BraceChecker implements Checker {

    @Override
    public String id() {
        return BraceAnalysis.RULE;
    }

    @Override
    public CheckResult check(SourceUnit unit) {
        return switch (GapRoundtrip.read(unit)) {
            case Outcome.Declined declined -> CheckResult.unparsable(declined.reason());
            case Outcome.Read read -> CheckResult.checked(findings(read.model()));
        };
    }

    /**
     * The findings of the multi-line body rule in a file, as the source model's own braces check reports them.
     *
     * @param model the file's source model
     *
     * @return the findings
     */
    static List<Finding> findings(SourceModel model) {
        List<Finding> findings = new ArrayList<>();
        for (BraceAnalysis.Body body : BraceAnalysis.analyze(model)) {
            int offset = BraceAnalysis.start(model, body.body());
            String message = "A multi-line " + body.kind().label() + " body must be a block";
            if (!body.repairable()) {
                message += "; not repairable: " + body.reason();
            }
            findings.add(
                new Finding(BraceAnalysis.RULE, model.line(offset), model.column(offset), message, body.repairable())
            );
        }
        return findings;
    }
}
