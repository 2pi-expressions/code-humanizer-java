// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import java.util.List;

/**
 * A layout rule: it checks a layout and gives each violation with its repair, if one is known.
 */
public interface Rule {

    /**
     * The rule's identifier, used in findings and in the rule map.
     *
     * @return the identifier
     */
    String id();

    /**
     * Checks a layout. Checking has no side effects.
     *
     * @param layout the file under the configuration
     *
     * @return the violations, in text order
     */
    List<Violation> check(Layout layout);
}
