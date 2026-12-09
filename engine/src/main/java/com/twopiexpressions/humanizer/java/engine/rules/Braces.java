// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EmptyStatementTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.TreePathScanner;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Rule;
import com.twopiexpressions.humanizer.java.engine.Violation;
import com.twopiexpressions.humanizer.java.syntax.Edit;
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.List;

/**
 * The braces rule: a body of {@code if}, {@code else}, {@code for}, enhanced {@code for}, {@code while}, or {@code do}
 * that is neither a block nor an empty statement must be a block when its statement spans lines. The analysis and the
 * repair are those of the gap layer's braces harness, which matched the OpenRewrite probe's output.
 */
public final class Braces {

    /**
     * A multi-line statement's bodies are blocks.
     */
    public static final String BRACES = "multiline-body-braces";

    /**
     * Not instantiable: static members only.
     */
    private Braces() {
        // Static members only.
    }

    /**
     * The rule.
     *
     * @return the rules of this slice
     */
    public static List<Rule> rules() {
        return List.of(new Rule() {
            @Override
            public String id() {
                return BRACES;
            }

            @Override
            public List<Violation> check(Layout layout) {
                return bodies(layout);
            }
        });
    }

    /**
     * Which body of its statement a body is.
     */
    private enum Kind {
        /**
         * The body of an {@code if}.
         */
        THEN("if"),

        /**
         * The body of an {@code else}.
         */
        ELSE("else"),

        /**
         * The body of a {@code for} or {@code while} loop.
         */
        LOOP("loop"),

        /**
         * The body of a {@code do} loop.
         */
        DO("do");

        private final String label;

        /**
         * Creates a kind.
         *
         * @param label how findings name the body
         */
        Kind(String label) {
            this.label = label;
        }
    }

    /**
     * A body that must become a block.
     *
     * @param owner the statement whose body it is
     * @param body the body
     * @param kind which body of the owner it is
     * @param keyword the {@code else} or {@code while} that follows the body, or {@code null}
     * @param reason why repair cannot brace it, or empty when it can
     * @param closing the line break and indentation before the closing brace that repair adds
     * @param inBlock whether the owner is a statement of a block, so that a comment trailing it can be moved
     */
    private record Body(
        StatementTree owner,
        StatementTree body,
        Kind kind,
        Token keyword,
        String reason,
        String closing,
        boolean inBlock
    ) {
    }

    /**
     * The trivia between two significant tokens: the whitespace before the first comment when it holds no line break,
     * the comments that trail the code before the trivia on its line, and the rest.
     *
     * @param tokens the trivia
     * @param trailingEnd the number of tokens up to and including the last trailing comment; 0 when none trail
     */
    private record Split(List<Token> tokens, int trailingEnd) {

        /**
         * Splits the trivia between two significant tokens.
         *
         * @param space the trivia, in order
         *
         * @return the split
         */
        static Split of(List<Token> space) {
            int firstComment = firstComment(space, 0);
            if (firstComment < 0 || hasLineBreak(space.subList(0, firstComment))) {
                return new Split(space, 0);
            }
            int index = firstComment;
            while (true) {
                int next = firstComment(space, index + 1);
                List<Token> suffix = space.subList(index + 1, next < 0 ? space.size() : next);
                if (hasLineBreak(suffix) || next < 0) {
                    return new Split(space, index + 1);
                }
                index = next;
            }
        }

        /**
         * Whether comments trail the code before the trivia, on its line.
         *
         * @return whether any do
         */
        boolean hasTrailing() {
            return trailingEnd > 0;
        }

        /**
         * Whether a comment follows the trailing ones, on a later line.
         *
         * @return whether one does
         */
        boolean remainingHasComment() {
            return firstComment(tokens, trailingEnd) >= 0;
        }

        /**
         * Whether the whitespace after the trailing comments holds a line break before any further comment.
         *
         * @return whether it does
         */
        boolean remainingWhitespaceHasLineBreak() {
            int next = firstComment(tokens, trailingEnd);
            return hasLineBreak(tokens.subList(trailingEnd, next < 0 ? tokens.size() : next));
        }

        /**
         * The offset after the last trailing comment, where an inserted closing brace goes.
         *
         * @return the offset
         */
        int trailingEndOffset() {
            return tokens.get(trailingEnd - 1).end();
        }

        /**
         * The index of the first comment from a position on.
         *
         * @param tokens the trivia
         * @param from where to start
         *
         * @return the index, or -1 when no comment follows
         */
        private static int firstComment(List<Token> tokens, int from) {
            for (int i = from; i < tokens.size(); i++) {
                if (tokens.get(i).kind().isComment()) {
                    return i;
                }
            }
            return -1;
        }
    }

    /**
     * A body of {@code if}, {@code else}, {@code for}, {@code while}, or {@code do} that is not a block and whose
     * statement spans lines is braced, so that a statement added to it cannot fall outside it unnoticed. Repair inserts
     * the braces where it can do so without moving a comment to another statement.
     *
     * @param layout the file's layout
     *
     * @return the violations
     */
    private static List<Violation> bodies(Layout layout) {
        SourceModel model = layout.model();
        List<Violation> violations = new ArrayList<>();
        for (Body body : analyze(model)) {
            int start = model.firstToken(body.body()).start();
            int end = model.lastToken(body.body()).end();
            String message = "A multi-line " + body.kind().label + " body must be a block";
            violations.add(
                body.reason().isEmpty()
                ? Violation.repairable(layout, BRACES, start, end, message, edits(model, body))
                : Violation.unrepairable(layout, BRACES, start, end, message + "; not repairable: " + body.reason())
            );
        }
        return violations;
    }

    /**
     * The bodies of the file's statements that are not blocks, each with the tokens around it that decide how to brace
     * it.
     *
     * @param model the file's source model
     *
     * @return the bodies
     */
    private static List<Body> analyze(SourceModel model) {
        BodyScanner scanner = new BodyScanner(model);
        scanner.scan(model.unit(), null);
        return scanner.bodies;
    }

    /**
     * Finds the multi-line bodies of {@code if}, {@code else}, and loop statements that are not blocks.
     */
    private static final class BodyScanner extends TreePathScanner<Void, Void> {

        /**
         * The file's source model.
         */
        private final SourceModel model;

        /**
         * The bodies found so far, in source order.
         */
        private final List<Body> bodies = new ArrayList<>();

        /**
         * Prepares a scan of one file.
         *
         * @param model the file's source model
         */
        BodyScanner(SourceModel model) {
            this.model = model;
        }

        @Override
        public Void visitIf(IfTree statement, Void unused) {
            if (model.line(start(model, statement)) < model.line(end(model, statement))) {
                StatementTree otherwise = statement.getElseStatement();
                if (candidate(statement.getThenStatement())) {
                    Token keyword = otherwise == null ? null : model.previousSignificant(
                        model.firstToken(otherwise)
                    );
                    bodies.add(body(statement, statement.getThenStatement(), Kind.THEN, keyword));
                }
                if (otherwise != null && candidate(otherwise) && !(otherwise instanceof IfTree)) {
                    bodies.add(body(statement, otherwise, Kind.ELSE, null));
                }
            }
            return super.visitIf(statement, unused);
        }

        @Override
        public Void visitForLoop(ForLoopTree loop, Void unused) {
            loop(loop, loop.getStatement());
            return super.visitForLoop(loop, unused);
        }

        @Override
        public Void visitEnhancedForLoop(EnhancedForLoopTree loop, Void unused) {
            loop(loop, loop.getStatement());
            return super.visitEnhancedForLoop(loop, unused);
        }

        @Override
        public Void visitWhileLoop(WhileLoopTree loop, Void unused) {
            loop(loop, loop.getStatement());
            return super.visitWhileLoop(loop, unused);
        }

        @Override
        public Void visitDoWhileLoop(DoWhileLoopTree loop, Void unused) {
            StatementTree body = loop.getStatement();
            if (candidate(body) && model.line(end(model, body)) > model.line(start(model, loop))) {
                bodies.add(body(loop, body, Kind.DO, model.nextSignificant(model.lastToken(body))));
            }
            return super.visitDoWhileLoop(loop, unused);
        }

        /**
         * The header of a loop ends at the token before its body.
         *
         * @param loop the loop
         * @param body the body
         */
        private void loop(StatementTree loop, StatementTree body) {
            if (candidate(body) && model.line(end(model, body)) > model.line(headerEnd(model, body))) {
                bodies.add(body(loop, body, Kind.LOOP, null));
            }
        }

        /**
         * Describes one body to brace, with the line break and indentation its closing brace takes.
         *
         * @param owner the statement whose body it is
         * @param body the body
         * @param kind the kind of body
         * @param keyword the {@code else} or {@code while} that follows the body, if any
         *
         * @return the body
         */
        private Body body(StatementTree owner, StatementTree body, Kind kind, Token keyword) {
            boolean inBlock = getCurrentPath().getParentPath().getLeaf() instanceof BlockTree;
            String closing = model.lineTerminatorAt(end(model, body)) + model.indentationAt(start(model, owner));
            return new Body(owner, body, kind, keyword, reason(owner, body, keyword, inBlock), closing, inBlock);
        }

        /**
         * Why bracing the body would change more than its braces.
         *
         * @param owner the statement whose body it is
         * @param body the body
         * @param keyword the {@code else} or {@code while} that follows the body, if any
         * @param inBlock whether the statement is in a block, rather than the body of another statement
         *
         * @return the reason, or an empty string when the body can be braced
         */
        private String reason(StatementTree owner, StatementTree body, Token keyword, boolean inBlock) {
            if (!startsOnLaterLine(model, body)) {
                return "the body starts on its header's line";
            }
            if (keyword != null) {
                return keywordReason(Split.of(between(model, model.lastToken(body), keyword)), keyword.value());
            }
            if (inBlock) {
                return Split.of(
                    following(model, model.lastToken(owner))
                ).remainingWhitespaceHasLineBreak() ? "" : "code follows the body on its line";
            }
            return restAfterSemicolon(
                model.restOfLine(end(model, body))
            ).isBlank() ? "" : "something follows the body on its line, outside its statement";
        }
    }

    /**
     * The edits that brace one body: an opening brace at the end of the header, and a closing brace on a line of its
     * own after the body, before the {@code else} or {@code while} that follows it. A comment that trails the body on
     * its line stays on that line.
     *
     * @param model the file's source model
     * @param body the body
     */
    private static List<Edit> edits(SourceModel model, Body body) {
        List<Edit> edits = new ArrayList<>();
        Token last = model.lastToken(body.body());
        edits.add(Edit.insert(headerEnd(model, body.body()), " {"));
        if (body.keyword() != null) {
            Split split = Split.of(between(model, last, body.keyword()));
            String kept = split.hasTrailing() ? model.text().substring(last.end(), split.trailingEndOffset()) : "";
            edits.add(new Edit(last.end(), body.keyword().start(), kept + body.closing() + "} "));
            return edits;
        }
        int closeAt = last.end();
        if (body.inBlock()) {
            Split split = Split.of(following(model, model.lastToken(body.owner())));
            if (split.hasTrailing()) {
                closeAt = split.trailingEndOffset();
            }
        }
        edits.add(Edit.insert(closeAt, body.closing() + "}"));
        return edits;
    }

    /**
     * The offset of a tree's first significant token.
     *
     * @param model the file's source model
     * @param tree the tree
     *
     * @return the offset
     */
    private static int start(SourceModel model, Tree tree) {
        return model.firstToken(tree).start();
    }

    /**
     * The offset after a nonempty statement's last significant token, before a final {@code ;}.
     *
     * @param model the file's source model
     * @param tree the tree
     */
    private static int end(SourceModel model, Tree tree) {
        Token last = model.lastToken(tree);
        if (last.value().equals(";")) {
            return model.previousSignificant(last).end();
        }
        return last.end();
    }

    /**
     * The last token of the header that a body follows: the token before the body.
     *
     * @param model the file's source model
     * @param body the body
     *
     * @return the token's end offset
     */
    private static int headerEnd(SourceModel model, Tree body) {
        return model.previousSignificant(model.firstToken(body)).end();
    }

    /**
     * The trivia between two tokens.
     *
     * @param model the file's source model
     * @param from the token before
     * @param to the token after
     *
     * @return the trivia, in order
     */
    private static List<Token> between(SourceModel model, Token from, Token to) {
        return model.tokens().subList(from.index() + 1, to.index());
    }

    /**
     * The trivia after a statement in a block, up to the next significant token.
     *
     * @param model the file's source model
     * @param token the final token of the statement
     *
     * @return the trivia, in order
     */
    private static List<Token> following(SourceModel model, Token token) {
        return between(model, token, model.nextSignificant(token));
    }

    /**
     * Whether trivia hold a line break.
     *
     * @param tokens the trivia
     *
     * @return whether they do
     */
    private static boolean hasLineBreak(List<Token> tokens) {
        for (Token token : tokens) {
            if (token.kind() == TokenKind.LINE_TERMINATOR) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a body is braced by this rule: a statement that is not a block, nor an empty statement, nor the
     * {@code if} of an {@code else if}.
     *
     * @param body the body
     *
     * @return whether it is a candidate
     */
    private static boolean candidate(StatementTree body) {
        return !(body instanceof BlockTree) && !(body instanceof EmptyStatementTree);
    }

    /**
     * Whether a line break, or a comment holding one, lies between the body and the token before it.
     *
     * @param model the file's source model
     * @param body the body
     */
    private static boolean startsOnLaterLine(SourceModel model, Tree body) {
        Token first = model.firstToken(body);
        for (Token token : between(model, model.previousSignificant(first), first)) {
            if (
                token.kind() == TokenKind.LINE_TERMINATOR
                || token.kind().isComment() && (token.text().indexOf('\n') >= 0 || token.text().indexOf('\r') >= 0)
            ) {
                return true;
            }
        }
        return false;
    }

    /**
     * Why a body cannot be braced because of the comments around the keyword that follows it, or {@code null} when it
     * can.
     *
     * @param split the trivia before the keyword
     * @param keyword the keyword, such as {@code else}
     *
     * @return the reason, or {@code null}
     */
    private static String keywordReason(Split split, String keyword) {
        if (split.remainingHasComment()) {
            return "a comment on a line of its own precedes " + keyword;
        }
        if (split.hasTrailing() && !split.remainingWhitespaceHasLineBreak()) {
            return "code follows a comment on the body's line";
        }
        return "";
    }

    /**
     * The text after a body's semicolon on its line, for telling a trailing comment from code.
     *
     * @param rest the rest of the line
     *
     * @return the text after the semicolon
     */
    private static String restAfterSemicolon(String rest) {
        String stripped = rest.stripLeading();
        return stripped.startsWith(";") ? stripped.substring(1) : stripped;
    }
}
