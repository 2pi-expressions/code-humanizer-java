// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.engine.rules.Blocks;
import com.twopiexpressions.humanizer.java.engine.rules.Braces;
import com.twopiexpressions.humanizer.java.engine.rules.Contents;
import com.twopiexpressions.humanizer.java.engine.rules.Continuations;
import com.twopiexpressions.humanizer.java.engine.rules.Declarations;
import com.twopiexpressions.humanizer.java.engine.rules.Javadoc;
import com.twopiexpressions.humanizer.java.engine.rules.Lists;
import com.twopiexpressions.humanizer.java.engine.rules.LongLines;
import com.twopiexpressions.humanizer.java.engine.rules.Operators;
import com.twopiexpressions.humanizer.java.engine.rules.Parentheses;
import com.twopiexpressions.humanizer.java.engine.rules.Whitespace;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The standard rules, in the order they run. Rules that decide where lines break run before the rules that indent
 * them, so that indentation is computed for the lines as they end up: the continuation rules, which move braces and
 * keywords between lines, the operator rule, and the parentheses that turn continuation lines into a block, run before
 * the block layout rules.
 */
public final class Rules {

    /**
     * Not instantiable: static members only.
     */
    private Rules() {
        // Static methods only.
    }

    /**
     * The standard rules.
     *
     * @return a new list of them, in order
     */
    public static List<Rule> standard() {
        List<Rule> rules = new ArrayList<>();
        rules.addAll(Whitespace.rules());
        rules.addAll(Continuations.rules());
        rules.addAll(Operators.rules());
        rules.addAll(Parentheses.rules());
        rules.addAll(Blocks.rules());
        rules.addAll(Braces.rules());
        rules.addAll(Lists.rules());
        rules.addAll(LongLines.rules());
        rules.addAll(Declarations.rules());
        rules.addAll(Contents.rules());
        rules.addAll(Javadoc.rules());
        return Collections.unmodifiableList(rules);
    }

    /**
     * An engine with the standard rules.
     *
     * @param config the configuration
     *
     * @return the engine
     */
    public static Engine engine(Configuration config) {
        return new Engine(config, standard());
    }
}
