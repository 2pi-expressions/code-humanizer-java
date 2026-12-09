// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What a transform did to one file.
 *
 * @param status whether the file changed or the transform does not support it
 * @param output the transformed bytes; the input bytes unless changed
 * @param repairedRules the rules whose violations the transform repaired
 * @param expectedFailure the invariant a deliberate mutation must break; set only by the mutation transform
 * @param regions the input lines a repair changed; when present, invariant I9 confines every change to them
 * @param detail why the transform declined the file; empty when it gives no reason
 */
public record TransformResult(
    Status status,
    byte[] output,
    Set<String> repairedRules,
    Optional<String> expectedFailure,
    Optional<List<LineRange>> regions,
    String detail
) {

    /**
     * The outcome of a transform.
     */
    public enum Status {
        /**
         * The transform made no change.
         */
        UNCHANGED,

        /**
         * The transform changed the file.
         */
        CHANGED,

        /**
         * The transform does not support the file and returns it unchanged.
         */
        UNSUPPORTED,
    }

    /**
     * A range of input lines.
     *
     * @param first the first line, 1-based
     * @param last the last line, inclusive
     */
    public record LineRange(int first, int last) {

        /**
         * Validates the range.
         */
        public LineRange {
            if (first < 1 || last < first) {
                throw new IllegalArgumentException("Invalid line range " + first + "-" + last);
            }
        }
    }

    /**
     * Validates and copies the components.
     */
    public TransformResult {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(output, "output");
        repairedRules = Set.copyOf(repairedRules);
        Objects.requireNonNull(expectedFailure, "expectedFailure");
        regions = regions.map(List::copyOf);
        Objects.requireNonNull(detail, "detail");
    }

    /**
     * A result without regions or detail.
     *
     * @param status what the transform did
     * @param output the output
     * @param repairedRules the rules whose repairs changed the file
     * @param expectedFailure the invariant a mutation should fail, if any
     */
    public TransformResult(Status status, byte[] output, Set<String> repairedRules, Optional<String> expectedFailure) {
        this(status, output, repairedRules, expectedFailure, Optional.empty(), "");
    }

    /**
     * No change.
     *
     * @param input the input
     */
    public static TransformResult unchanged(byte[] input) {
        return new TransformResult(Status.UNCHANGED, input, Set.of(), Optional.empty());
    }

    /**
     * The transform does not handle this file and gives no reason.
     *
     * @param input the input
     */
    public static TransformResult unsupported(byte[] input) {
        return unsupported(input, "");
    }

    /**
     * The transform does not handle this file, for a reason.
     *
     * @param input the input
     * @param reason why the transform does not support the file
     */
    public static TransformResult unsupported(byte[] input, String reason) {
        return new TransformResult(Status.UNSUPPORTED, input, Set.of(), Optional.empty(), Optional.empty(), reason);
    }

    /**
     * A change.
     *
     * @param output the output
     */
    public static TransformResult changed(byte[] output) {
        return new TransformResult(Status.CHANGED, output, Set.of(), Optional.empty());
    }

    /**
     * A deliberate change that must break an invariant.
     *
     * @param output the output
     * @param invariant the invariant the mutation should fail
     */
    public static TransformResult mutated(byte[] output, String invariant) {
        return new TransformResult(Status.CHANGED, output, Set.of(), Optional.of(invariant));
    }

    /**
     * A repair confined to regions of the input.
     *
     * @param output the output
     * @param rules the rules whose repairs changed the file
     * @param regions the reported regions
     */
    public static TransformResult repaired(byte[] output, Set<String> rules, List<LineRange> regions) {
        return new TransformResult(Status.CHANGED, output, rules, Optional.empty(), Optional.of(regions), "");
    }
}
