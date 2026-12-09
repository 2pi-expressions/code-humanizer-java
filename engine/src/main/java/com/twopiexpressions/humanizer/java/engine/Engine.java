// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Runs an ordered list of rules. Checking reports the findings of all of them. Repair applies one rule's edits per
 * pass, reads the result again, and repeats until no rule has a repairable violation.
 */
public final class Engine {

    /**
     * The most passes a repair may make; each pass repairs at least one violation.
     */
    public static final int MAXIMUM_PASSES = 2_000;

    private final Configuration config;
    private final List<Rule> rules;

    /**
     * An engine.
     *
     * @param config the configuration
     * @param rules the rules, in the order they run
     */
    public Engine(Configuration config, List<Rule> rules) {
        this.config = Objects.requireNonNull(config, "config");
        this.rules = List.copyOf(rules);
        config.maxLineLength();
    }

    /**
     * The configuration.
     *
     * @return the configuration
     */
    public Configuration config() {
        return config;
    }

    /**
     * The rules, in the order they run.
     *
     * @return the rules
     */
    public List<Rule> rules() {
        return rules;
    }

    /**
     * Checks a file with every rule.
     *
     * @param model the file
     *
     * @return the findings, sorted by offset and then by rule
     */
    public List<Finding> check(SourceModel model) {
        Layout layout = new Layout(model, config);
        return check(layout, null);
    }

    /**
     * Reports findings relevant to the selected original lines and labels repairs that would cross the boundary.
     *
     * @param model the file
     * @param scope the selected original lines and the spillover policy
     *
     * @return the relevant findings, sorted by offset and then by rule
     */
    public List<Finding> check(SourceModel model, RepairScope scope) {
        Layout layout = new Layout(model, config);
        return check(layout, new ScopedEdits(layout, scope));
    }

    private List<Finding> check(Layout layout, ScopedEdits scope) {
        List<int[]> unformatted = unformatted(layout);
        List<Finding> findings = new ArrayList<>();
        for (Rule rule : rules) {
            for (Violation violation : rule.check(layout)) {
                Finding finding = violation.finding();
                if (touches(unformatted, finding.start(), finding.end())) {
                    continue;
                }
                if (
                    finding.repairable() && violation.repair().stream().anyMatch(
                        edit -> touches(unformatted, edit.start(), edit.end())
                    )
                ) {
                    finding = new Finding(
                        finding.rule(),
                        finding.start(),
                        finding.end(),
                        finding.line(),
                        finding.column(),
                        finding.message() + "; its repair would change a region left unformatted",
                        false
                    );
                }
                if (scope != null) {
                    ScopedEdits.Impact impact = scope.impact(layout, violation);
                    if (!impact.relevant()) {
                        continue;
                    }
                    if (finding.repairable() && !impact.allowed()) {
                        finding = new Finding(
                            finding.rule(),
                            finding.start(),
                            finding.end(),
                            finding.line(),
                            finding.column(),
                            finding.message() + "; its repair would change lines outside the selection",
                            false
                        );
                    }
                }
                findings.add(finding);
            }
        }
        findings.sort(Comparator.comparingInt(Finding::start).thenComparing(Finding::rule));
        return findings;
    }

    /**
     * Repairs a file. Each pass applies the non-overlapping edits of the first rule, in order, that has a repairable
     * violation, and reads the result again.
     *
     * @param model
     *     the file
     *
     * @return
     *     the result
     *
     * @throws RepairException
     *     when the passes return to an earlier text, do not settle, or produce a text the gap layer declines
     */
    public RepairResult repair(SourceModel model) {
        return repair(model, null);
    }

    /**
     * Repairs within the selected original lines using the requested spillover policy.
     *
     * @param model
     *     the file
     *
     * @param selection
     *     the selected original lines and the spillover policy, or {@code null} to repair the entire file
     *
     * @return
     *     the result
     *
     * @throws RepairException
     *     when the passes return to an earlier text, do not settle, or produce a text the gap layer declines
     */
    public RepairResult repair(SourceModel model, RepairScope selection) {
        Map<String, Integer> seen = new HashMap<>();
        seen.put(model.text(), 0);
        SourceModel current = model;
        List<RepairResult.Pass> done = new ArrayList<>();
        int passes = 0;
        Layout layout = new Layout(current, config);
        ScopedEdits scope = selection == null ? null : new ScopedEdits(layout, selection);
        while (true) {
            Pass pass = nextPass(layout, scope);
            if (pass == null) {
                return new RepairResult(current, done, check(layout, scope));
            }
            passes++;
            done.add(new RepairResult.Pass(pass.rule, pass.edits));
            if (passes > MAXIMUM_PASSES) {
                throw new RepairException(
                    RepairException.DIVERGES, "pass " + passes + " of rule " + pass.rule + " still changes the file"
                );
            }
            Outcome outcome = current.edit(pass.edits);
            if (outcome instanceof Outcome.Declined) {
                throw new RepairException(
                    RepairException.INVALID,

                    "rule " + pass.rule + " produced a file the gap layer declines: "
                    + ((Outcome.Declined) outcome).reason()
                );
            }
            current = ((Outcome.Read) outcome).model();
            if (scope != null) {
                scope.advance(layout, pass.edits, current.text().length());
            }
            layout = new Layout(current, config);
            Integer earlier = seen.putIfAbsent(current.text(), passes);
            if (earlier != null) {
                throw new RepairException(
                    RepairException.CYCLE,

                    "pass " + passes + " of rule " + pass.rule
                    + " returned to the text after pass " + earlier + ", a cycle of " + (passes - earlier) + " passes"
                );
            }
        }
    }

    /**
     * One pass of a repair: the rule whose edits it applies, and those edits.
     */
    private static final class Pass {
        /**
         * The rule's identifier.
         */
        final String rule;

        /**
         * The edits, which do not overlap.
         */
        final List<Edit> edits;

        /**
         * Creates a pass.
         *
         * @param rule the rule's identifier
         * @param edits the edits
         */
        Pass(String rule, List<Edit> edits) {
            this.rule = rule;
            this.edits = edits;
        }
    }

    /**
     * The edits of the first rule with a repairable violation, without overlaps, or {@code null}.
     *
     * @param layout the file's layout
     * @param scope the selected lines' ownership tracker, or {@code null} to repair the entire file
     *
     * @return the pass, or {@code null} when nothing is left to repair
     */
    private Pass nextPass(Layout layout, ScopedEdits scope) {
        List<int[]> unformatted = unformatted(layout);
        Pass expansion = null;
        int expansionCost = Integer.MAX_VALUE;
        for (Rule rule : rules) {
            List<Edit> edits = new ArrayList<>();
            List<int[]> taken = new ArrayList<>();
            for (Violation violation : rule.check(layout)) {
                if (
                    !violation.finding().repairable() || overlaps(taken, violation.repair())
                    || touches(unformatted, violation.finding().start(), violation.finding().end())
                    || violation.repair().stream().anyMatch(edit -> touches(unformatted, edit.start(), edit.end()))
                ) {
                    continue;
                }
                if (scope != null) {
                    ScopedEdits.Impact impact = scope.impact(layout, violation);
                    if (!impact.relevant() || !impact.allowed()) {
                        continue;
                    }
                    if (impact.cost() > 0) {
                        if (impact.cost() < expansionCost) {
                            expansion = new Pass(rule.id(), violation.repair());
                            expansionCost = impact.cost();
                        }
                        continue;
                    }
                }
                for (Edit edit : violation.repair()) {
                    taken.add(new int[] { edit.start(), edit.end() });
                }
                edits.addAll(violation.repair());
            }
            if (!edits.isEmpty()) {
                return new Pass(rule.id(), edits);
            }
        }
        return expansion;
    }

    /**
     * The ranges left unformatted: from the start of the line of a comment that holds {@code @formatter:off} to the end
     * of the line of the next comment that holds {@code @formatter:on}, or to the end of the file. These are the markers
     * that Eclipse, IntelliJ IDEA, and spring-javaformat honor. No finding inside them is reported, and no repair
     * touches them.
     *
     * @param layout the file's physical lines and source tokens
     * @return the ranges, in order, as start and end offsets
     */
    static List<int[]> unformatted(Layout layout) {
        List<int[]> ranges = new ArrayList<>();
        String text = layout.text();
        int start = -1;
        for (Token token : layout.model().tokens()) {
            if (!token.kind().isComment()) {
                continue;
            }
            String comment = text.substring(token.start(), token.end());
            if (start < 0 && comment.contains("@formatter:off")) {
                start = layout.lineOf(token.start()).start();
            } else if (start >= 0 && comment.contains("@formatter:on")) {
                int end = layout.lineOf(token.end() - 1).end();
                ranges.add(new int[] {start, end});
                start = -1;
            }
        }
        if (start >= 0) {
            ranges.add(new int[] {start, text.length()});
        }
        return ranges;
    }

    /** Whether a range of offsets, possibly empty, touches one of the ranges left unformatted. */
    static boolean touches(List<int[]> ranges, int start, int end) {
        for (int[] range : ranges) {
            if (start < range[1] && (start == end ? start >= range[0] : end > range[0])) {
                return true;
            }
        }
        return false;
    }

    /** Whether edits touch a range already taken. An insertion at the end of a replaced range touches it. */
    private static boolean overlaps(List<int[]> taken, List<Edit> edits) {
        for (Edit edit : edits) {
            for (int[] range : taken) {
                boolean bothInsertions = edit.start() == edit.end() && range[0] == range[1];
                if (bothInsertions ? edit.start() == range[0] : edit.start() <= range[1] && range[0] <= edit.end()) {
                    return true;
                }
            }
        }
        return false;
    }
}
