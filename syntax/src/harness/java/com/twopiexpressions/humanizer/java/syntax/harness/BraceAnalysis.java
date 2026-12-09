// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax.harness;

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
import com.twopiexpressions.humanizer.java.syntax.SourceModel;
import com.twopiexpressions.humanizer.java.syntax.Token;
import com.twopiexpressions.humanizer.java.syntax.TokenKind;
import java.util.ArrayList;
import java.util.List;

/**
 * Rule {@value #RULE}: a body of {@code if}, {@code else}, {@code for}, enhanced {@code for}, {@code while}, or
 * {@code do} that is not a block or an empty statement must be a block when its statement spans lines. This class
 * finds such bodies and decides which of them the repair can brace, as the OpenRewrite probe's analysis did.
 */
final class BraceAnalysis {

    /**
     * The rule's identifier.
     */
    static final String RULE = "multiline-body-braces";

    /**
     * Which body of its statement a body is.
     */
    enum Kind {
        /**
         * The body of an {@code if}.
         */
        THEN("if"),

        /**
         * The body of an {@code else}.
         */
        ELSE("else"),

        /**
         * The body of a {@code for}, an enhanced {@code for}, or a {@code while}.
         */
        LOOP("loop"),

        /**
         * The body of a {@code do}.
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

        /**
         * The word used in messages.
         */
        String label() {
            return label;
        }
    }

    /**
     * A body that must become a block.
     *
     * @param owner the statement whose body it is
     * @param body the body
     * @param kind which body of the owner it is
     * @param keyword the {@code else} or {@code while} that follows the body, or {@code null}
     * @param reason why the repair cannot brace it, or empty when it can
     * @param closing the line break and indentation before the closing brace the repair adds
     * @param inBlock whether the owner is a statement of a block, so that a comment trailing it can be moved
     */
    record Body(
        StatementTree owner,
        StatementTree body,
        Kind kind,
        Token keyword,
        String reason,
        String closing,
        boolean inBlock
    ) {
        /**
         * Whether the repair can brace this body.
         */
        boolean repairable() {
            return reason.isEmpty();
        }
    }

    /**
     * The trivia between two significant tokens, divided as the probe divided a space: the whitespace before the first
     * comment when it holds no line break, the comments that trail the code before the space on its line, and the
     * rest.
     *
     * @param tokens the trivia
     * @param trailingEnd the number of tokens up to and including the last trailing comment; 0 when none trail
     */
    record Split(List<Token> tokens, int trailingEnd) {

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
         * Whether the rest holds a comment.
         */
        boolean remainingHasComment() {
            return firstComment(tokens, trailingEnd) >= 0;
        }

        /**
         * Whether the whitespace that begins the rest holds a line break.
         */
        boolean remainingWhitespaceHasLineBreak() {
            int next = firstComment(tokens, trailingEnd);
            return hasLineBreak(tokens.subList(trailingEnd, next < 0 ? tokens.size() : next));
        }

        /**
         * The offset after the last trailing comment.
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
     * Not instantiable: static members only.
     */
    private BraceAnalysis() {
        // Static methods only.
    }

    /**
     * The bodies of a file that the rule requires to be blocks, in source order.
     *
     * @param model the file's source model
     */
    static List<Body> analyze(SourceModel model) {
        List<Body> bodies = new ArrayList<>();
        new TreePathScanner<Void, Void>() {
            @Override
            public Void visitIf(IfTree statement, Void unused) {
                if (model.line(start(model, statement)) < model.line(end(model, statement))) {
                    StatementTree otherwise = statement.getElseStatement();
                    if (candidate(statement.getThenStatement())) {
                        Token keyword = (
                            otherwise == null
                            ? null
                            : model.previousSignificant(model.firstToken(otherwise))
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
                    Token keyword = model.nextSignificant(model.lastToken(body));
                    bodies.add(body(loop, body, Kind.DO, keyword));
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

            private Body body(StatementTree owner, StatementTree body, Kind kind, Token keyword) {
                boolean inBlock = getCurrentPath().getParentPath().getLeaf() instanceof BlockTree;
                int bodyEnd = end(model, body);
                String closing = model.lineTerminatorAt(bodyEnd) + model.indentationAt(start(model, owner));
                String reason;
                if (!startsOnLaterLine(model, body)) {
                    reason = "the body starts on its header's line";
                } else if (keyword != null) {
                    reason = keywordReason(Split.of(between(model, model.lastToken(body), keyword)), keyword.value());
                } else if (inBlock) {
                    reason = blockReason(Split.of(following(model, model.lastToken(owner))));
                } else {
                    reason = (
                        restAfterSemicolon(model.restOfLine(bodyEnd)).isBlank()
                        ? ""
                        : "something follows the body on its line, outside its statement"
                    );
                }
                return new Body(owner, body, kind, keyword, reason, closing, inBlock);
            }
        }.scan(model.unit(), null);
        return bodies;
    }

    /**
     * The offset of a tree's first significant token.
     *
     * @param model the file's source model
     * @param tree the tree
     */
    static int start(SourceModel model, Tree tree) {
        return model.firstToken(tree).start();
    }

    /**
     * The offset after a tree's last significant token, before a final {@code ;}, as the probe measured it.
     *
     * @param model the file's source model
     * @param tree the tree
     */
    static int end(SourceModel model, Tree tree) {
        Token last = model.lastToken(tree);
        if (
            last.value().equals(";") && model.previousSignificant(last) != null
            && model.previousSignificant(last).start() >= model.element(tree).start()
        ) {
            return model.previousSignificant(last).end();
        }
        return last.end();
    }

    /**
     * The offset where a body's header ends: after the significant token before the body.
     *
     * @param model the file's source model
     * @param body the body
     */
    static int headerEnd(SourceModel model, Tree body) {
        return model.previousSignificant(model.firstToken(body)).end();
    }

    /**
     * The trivia between two tokens.
     *
     * @param model the file's source model
     * @param from the token after which to look
     * @param to the token before which to stop
     */
    static List<Token> between(SourceModel model, Token from, Token to) {
        return model.tokens().subList(from.index() + 1, to.index());
    }

    /**
     * The trivia after a token, up to the next significant token or the end.
     *
     * @param model the file's source model
     * @param token the token
     */
    static List<Token> following(SourceModel model, Token token) {
        Token next = model.nextSignificant(token);
        return model.tokens().subList(token.index() + 1, next == null ? model.tokens().size() : next.index());
    }

    /**
     * Whether trivia hold a line break.
     *
     * @param tokens the trivia
     *
     * @return whether they do
     */
    static boolean hasLineBreak(List<Token> tokens) {
        for (Token token : tokens) {
            if (token.kind() == TokenKind.LINE_TERMINATOR) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a body needs braces when its statement spans lines: a statement that is neither a block nor empty.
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
     * Why a body cannot be braced because of the comments around the keyword that follows it, or an empty string.
     *
     * @param split the trivia before the keyword
     * @param keyword the keyword, such as {@code else}
     *
     * @return the reason, or an empty string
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
     * Why a body cannot be braced because code follows it on its line, or an empty string.
     *
     * @param split the trivia after the body
     *
     * @return the reason, or an empty string
     */
    private static String blockReason(Split split) {
        return split.remainingWhitespaceHasLineBreak() ? "" : "code follows the body on its line";
    }

    /**
     * The text after a body's semicolon on its line.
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
