// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.check;

/**
 * One rule violation reported by a checker.
 *
 * @param rule the rule identifier
 * @param line the 1-based line, or 0 when unknown
 * @param column the 1-based column, or 0 when unknown
 * @param message the checker's message
 * @param repairable whether the checker's implementation can repair it
 */
public record Finding(String rule, int line, int column, String message, boolean repairable) {
}
