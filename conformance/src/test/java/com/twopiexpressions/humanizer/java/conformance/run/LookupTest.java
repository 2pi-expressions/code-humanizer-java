// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.conformance.check.Checkers;
import com.twopiexpressions.humanizer.java.conformance.check.ServiceTestChecker;
import com.twopiexpressions.humanizer.java.conformance.transform.Identity;
import com.twopiexpressions.humanizer.java.conformance.transform.ServiceTestTransformer;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformers;
import org.junit.jupiter.api.Test;

class LookupTest {

    @Test
    void findsBuiltInAndServiceTransforms() {
        assertThat(Transformers.byId("identity")).isInstanceOf(Identity.class);
        assertThat(Transformers.byId("service-test")).isInstanceOf(ServiceTestTransformer.class);
        assertThatThrownBy(() -> Transformers.byId("nothing")).hasMessage("Unknown transform: nothing");
    }

    @Test
    void findsServiceCheckers() {
        assertThat(Checkers.byId("service-test")).isInstanceOf(ServiceTestChecker.class);
        assertThatThrownBy(() -> Checkers.byId("nothing")).hasMessage("Unknown checker: nothing");
    }
}
