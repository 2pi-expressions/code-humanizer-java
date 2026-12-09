// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.check;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import java.util.List;

/**
 * A checker found only through {@code META-INF/services}.
 */
public final class ServiceTestChecker implements Checker {

    @Override
    public String id() {
        return "service-test";
    }

    @Override
    public CheckResult check(SourceUnit unit) {
        return CheckResult.checked(List.of());
    }
}
