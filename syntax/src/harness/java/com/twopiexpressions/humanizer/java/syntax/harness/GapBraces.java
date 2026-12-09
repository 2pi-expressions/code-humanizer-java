// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.StatementTree;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.transform.RepeatedPasses;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult.LineRange;
import com.twopiexpressions.humanizer.java.conformance.transform.Transformer;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.Outcome;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The repair of rule {@code multiline-body-braces}, as text edits on the gap layer's model: it braces every repairable
 * body, reads the result again, and repeats until nothing is left to repair. Its output equals the OpenRewrite probe's
 * repair, which edited OpenRewrite's tree.
 */
public final class GapBraces implements Transformer {

    /**
     * Each pass braces bodies at most one nesting level deeper; real code stays far below this.
     */
    private static final int MAXIMUM_PASSES = 16;

    @Override
    public String id() {
        return "gap-braces";
    }

    @Override
    public Optional<String> pairedChecker() {
        return Optional.of(BraceAnalysis.RULE);
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        return switch (GapRoundtrip.read(unit)) {
            case Outcome.Declined declined -> TransformResult.unsupported(unit.bytes(), declined.reason());
            case Outcome.Read read -> repair(unit, read.model());
        };
    }

    /**
     * Braces repairable bodies until none remain. Bracing a statement can make a body inside it repairable, because
     * the body is then directly in a block. Such a body lies within the first pass's regions, which are the ones
     * reported.
     *
     * @param unit the corpus file
     * @param model the file's source model
     */
    private static TransformResult repair(SourceUnit unit, SourceModel model) {
        List<BraceAnalysis.Body> first = repairable(model);
        if (first.isEmpty()) {
            return TransformResult.unchanged(unit.bytes());
        }
        List<LineRange> regions = regions(model, first);
        SourceModel settled = RepeatedPasses.untilSettled(model, GapBraces::pass, SourceModel::text, MAXIMUM_PASSES);
        return TransformResult.repaired(settled.bytes(), Set.of(BraceAnalysis.RULE), regions);
    }

    /**
     * One pass of the braces repair: the bodies that can be braced now, braced.
     *
     * @param model the file's source model
     *
     * @return the repaired model, or empty when nothing is left to brace
     */
    private static Optional<SourceModel> pass(SourceModel model) {
        List<BraceAnalysis.Body> repairable = repairable(model);
        if (repairable.isEmpty()) {
            return Optional.empty();
        }
        return switch (model.edit(edits(model, repairable))) {
            case Outcome.Read read -> Optional.of(read.model());
            case Outcome.Declined declined -> throw new IllegalStateException(
                "The braced text is declined: " + declined.reason()
            );
        };
    }

    /**
     * The bodies that can be braced in a file.
     *
     * @param model the file's source model
     *
     * @return the bodies
     */
    private static List<BraceAnalysis.Body> repairable(SourceModel model) {
        return BraceAnalysis.analyze(model).stream().filter(BraceAnalysis.Body::repairable).toList();
    }

    /**
     * The edits of one pass. They are generated inner bodies first, so that edits at one offset keep that order: an
     * inner closing brace comes before an outer one.
     *
     * @param model the file's source model
     * @param bodies the bodies
     */
    static List<Edit> edits(SourceModel model, List<BraceAnalysis.Body> bodies) {
        List<Edit> edits = new ArrayList<>();
        for (int i = bodies.size() - 1; i >= 0; i--) {
            BraceAnalysis.Body body = bodies.get(i);
            Token last = model.lastToken(body.body());
            edits.add(Edit.insert(BraceAnalysis.headerEnd(model, body.body()), " {"));

            if (body.keyword() != null) {
                BraceAnalysis.Split split = BraceAnalysis.Split.of(BraceAnalysis.between(model, last, body.keyword()));
                String kept = split.hasTrailing() ? model.text().substring(last.end(), split.trailingEndOffset()) : "";
                edits.add(new Edit(last.end(), body.keyword().start(), kept + body.closing() + "} "));
                continue;
            }
            int closeAt = last.end();
            if (body.inBlock()) {
                BraceAnalysis.Split split = BraceAnalysis.Split.of(
                    BraceAnalysis.following(model, model.lastToken(body.owner()))
                );
                if (split.hasTrailing()) {
                    closeAt = split.trailingEndOffset();
                }
            }
            edits.add(Edit.insert(closeAt, body.closing() + "}"));

            if (
                body.kind() == BraceAnalysis.Kind.ELSE
                && ((IfTree) body.owner()).getThenStatement() instanceof BlockTree
            ) {
                Token elseKeyword = model.previousSignificant(model.firstToken(body.body()));
                Token thenEnd = model.lastToken(((IfTree) body.owner()).getThenStatement());
                List<Token> space = BraceAnalysis.between(model, thenEnd, elseKeyword);
                if (space.stream().noneMatch(token -> token.kind().isComment())) {
                    edits.add(new Edit(thenEnd.end(), elseKeyword.start(), " "));
                }
            }
        }
        return edits;
    }

    /**
     * The input lines a pass changes: each braced statement's lines, merged.
     *
     * @param model the file's source model
     * @param repairable the bodies the pass braces
     *
     * @return the line ranges
     */
    private static List<LineRange> regions(SourceModel model, List<BraceAnalysis.Body> repairable) {
        List<LineRange> regions = new ArrayList<>();
        for (BraceAnalysis.Body body : repairable) {
            StatementTree owner = body.owner();
            regions.add(
                new LineRange(model.line(BraceAnalysis.start(model, owner)), model.line(model.lastToken(owner).start()))
            );
        }
        return merge(regions);
    }

    /**
     * Merges overlapping ranges, which nested braced statements produce.
     *
     * @param ranges the ranges
     */
    static List<LineRange> merge(List<LineRange> ranges) {
        List<LineRange> sorted = ranges.stream().sorted(Comparator.comparingInt(LineRange::first)).toList();
        List<LineRange> merged = new ArrayList<>();
        for (LineRange range : sorted) {
            if (!merged.isEmpty() && range.first() <= merged.getLast().last()) {
                LineRange previous = merged.removeLast();
                merged.add(new LineRange(previous.first(), Math.max(previous.last(), range.last())));
            } else {
                merged.add(range);
            }
        }
        return merged;
    }
}
