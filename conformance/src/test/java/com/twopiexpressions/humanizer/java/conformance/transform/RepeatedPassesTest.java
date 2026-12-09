// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class RepeatedPassesTest {

    @Test
    void returnsTheSettledState() {
        Function<Integer, Optional<Integer>> countToThree = n -> n < 3 ? Optional.of(n + 1) : Optional.empty();

        assertThat(RepeatedPasses.untilSettled(0, countToThree, String::valueOf, 3)).isEqualTo(3);
    }

    @Test
    void detectsAPassThatChangesNothing() {
        assertThatThrownBy(() -> RepeatedPasses.untilSettled("a", Optional::of, s -> s, 10))
        .isInstanceOfSatisfying(
            RepairLoopException.class, e -> assertThat(e.kind()).isEqualTo(RepairLoopException.CYCLE)
        )
        .hasMessage("pass 1 returned to the state after pass 0, a cycle of 1 pass");
    }

    @Test
    void detectsCyclesOfAnyLength() {
        assertThatThrownBy(() -> RepeatedPasses.untilSettled("a", rotate(List.of("a", "b"), 0), s -> s, 10))
        .hasMessage("pass 2 returned to the state after pass 0, a cycle of 2 passes");

        assertThatThrownBy(() -> RepeatedPasses.untilSettled("x", rotate(List.of("x", "a", "b", "c"), 1), s -> s, 10))
        .hasMessage("pass 4 returned to the state after pass 1, a cycle of 3 passes");
    }

    @Test
    void reportsPassesThatNeverSettle() {
        assertThatThrownBy(() -> RepeatedPasses.untilSettled(0, n -> Optional.of(n + 1), String::valueOf, 5))
        .isInstanceOfSatisfying(
            RepairLoopException.class, e -> assertThat(e.kind()).isEqualTo(RepairLoopException.DIVERGES)
        )
        .hasMessage("pass 6 still changed the state, after the maximum of 5 passes");
    }

    /**
     * Steps through the states in order, and after the last returns to the state at an index.
     *
     * @param states the states in order
     * @param wrapTo the index of the state that follows the last one
     *
     * @return a pass that maps each state to the next
     */
    private static Function<String, Optional<String>> rotate(List<String> states, int wrapTo) {
        return state -> {
            int next = states.indexOf(state) + 1;
            return Optional.of(states.get(next < states.size() ? next : wrapTo));
        };
    }
}
