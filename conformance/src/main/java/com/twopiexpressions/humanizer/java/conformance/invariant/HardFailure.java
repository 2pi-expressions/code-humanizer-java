// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

/**
 * A condition that fails a run.
 *
 * @param kind
 *     {@code I1} to {@code I9}, {@code LEXER_DISAGREES}, {@code REPAIR_INCOMPLETE}, {@code REPAIR_CYCLE},
 *     {@code REPAIR_DIVERGES}, or {@code MUTATION_UNDETECTED}
 *
 * @param detail
 *     a human-readable description
 */
public record HardFailure(String kind, String detail) {
}
