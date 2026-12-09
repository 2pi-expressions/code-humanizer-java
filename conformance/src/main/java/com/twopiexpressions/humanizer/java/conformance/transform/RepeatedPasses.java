// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Repeats a pass until it reports nothing left to do. Every state is remembered by a key, so a pass that returns to an
 * earlier state, which closes a cycle of any length, is detected instead of looping forever.
 */
public final class RepeatedPasses {

    /**
     * Not instantiable: static members only.
     */
    private RepeatedPasses() {
        // Static methods only.
    }

    /**
     * Applies passes until one returns empty, and returns the state they settled on.
     *
     * @param initial the state before the first pass
     * @param pass the next state, or empty when there is nothing left to do
     * @param key identifies a state: equal keys mean equal states
     * @param maximumPasses how many passes may change the state
     * @param <T> the type of the state
     *
     * @return the settled state
     *
     * @throws RepairLoopException when a pass returns to an earlier state, or a pass after the maximum still changes it
     */
    public static <T> T untilSettled(
        T initial, Function<T, Optional<T>> pass, Function<T, String> key, int maximumPasses
    ) {
        Map<String, Integer> seen = new HashMap<>();
        seen.put(key.apply(initial), 0);
        T state = initial;

        for (int count = 1; ; count++) {
            Optional<T> next = pass.apply(state);

            if (next.isEmpty()) {
                return state;
            }
            Integer earlier = seen.putIfAbsent(key.apply(next.get()), count);

            if (earlier != null) {
                int length = count - earlier;
                String cycle = "a cycle of " + length + (length == 1 ? " pass" : " passes");
                throw new RepairLoopException(
                    RepairLoopException.CYCLE,
                    "pass " + count + " returned to the state after pass " + earlier + ", " + cycle
                );
            }
            if (count > maximumPasses) {
                throw new RepairLoopException(
                    RepairLoopException.DIVERGES,
                    "pass " + count + " still changed the state, after the maximum of " + maximumPasses + " passes"
                );
            }
            state = next.get();
        }
    }
}
