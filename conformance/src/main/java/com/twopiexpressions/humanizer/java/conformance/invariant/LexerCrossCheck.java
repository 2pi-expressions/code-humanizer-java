// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.conformance.source.Comment;
import com.twopiexpressions.humanizer.java.conformance.source.Lexed;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import com.twopiexpressions.humanizer.java.conformance.source.Span;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Guards the lexer that I7 relies on. No lexer comment may overlap a javac literal or identifier, and every doc
 * comment javac attaches must be the doc comment the lexer finds before the declaration.
 */
public final class LexerCrossCheck {

    /**
     * Not instantiable: static members only.
     */
    private LexerCrossCheck() {
        // Static methods only.
    }

    /**
     * The first disagreement between the lexer and javac, if any.
     *
     * @param source the source
     * @param lexed the harness lexer's comments and literals of the same file
     */
    public static Optional<String> check(ParsedSource source, Lexed lexed) {
        Optional<String> overlap = overlap(source, lexed);
        return overlap.isPresent() ? overlap : docComments(source, lexed);
    }

    /**
     * The first lexer comment that overlaps a literal or an identifier of javac's tree, which would mean the lexer is
     * wrong.
     *
     * @param source the parsed file
     * @param lexed the lexer's comments and literals
     *
     * @return the problem, or empty
     */
    private static Optional<String> overlap(ParsedSource source, Lexed lexed) {
        List<String> problems = new ArrayList<>();

        new TreeScanner<Void, Void>() {
            @Override
            public Void visitLiteral(LiteralTree node, Void unused) {
                test(node);
                return null;
            }

            @Override
            public Void visitIdentifier(IdentifierTree node, Void unused) {
                test(node);
                return null;
            }

            private void test(Tree node) {
                long start = source.start(node);
                long end = source.end(node);
                // Invariant: javac's parser gives every identifier and literal it reads a start. Only the identifier
                // it adds for an enum constant's implicit constructor call has no end, and so no range to compare.
                assert start >= 0 : "javac positions every identifier and literal";
                if (problems.isEmpty() && end > start && Span.overlaps(lexed.comments(), (int) start, (int) end)) {
                    String spelling = source.text().substring((int) start, (int) end);
                    problems.add(
                        "a lexer comment overlaps " + node.getKind() + " '" + abbreviate(
                            spelling
                        ) + "' at offset " + start
                    );
                }
            }
        }.scan(source.unit(), null);
        return problems.stream().findFirst();
    }

    /**
     * The first documentation comment of javac's that no lexer comment matches.
     *
     * @param source the parsed file
     * @param lexed the lexer's comments and literals
     *
     * @return the problem, or empty
     */
    private static Optional<String> docComments(ParsedSource source, Lexed lexed) {
        List<String> problems = new ArrayList<>();

        new TreePathScanner<Void, Void>() {
            @Override
            public Void visitClass(ClassTree node, Void unused) {
                test(node);
                return super.visitClass(node, unused);
            }

            @Override
            public Void visitMethod(MethodTree node, Void unused) {
                test(node);
                return super.visitMethod(node, unused);
            }

            @Override
            public Void visitVariable(VariableTree node, Void unused) {
                test(node);
                return super.visitVariable(node, unused);
            }

            private void test(Tree node) {
                String doc = problems.isEmpty() ? source.trees().getDocComment(getCurrentPath()) : null;

                if (doc == null) {
                    return;
                }
                long start = source.start(node);
                // Invariant: javac attaches a written documentation comment only to a declaration it read, and it
                // positions each one. Without a start the lexer's comment could not be located.
                assert start >= 0 : "javac positions every documented declaration";
                String expected = CommentText.collapse(doc);
                String found = attachedDoc(source.text(), lexed.comments(), (int) start);
                String actual = found == null ? null : CommentText.collapse(found);

                if (!Objects.equals(expected, actual)) {
                    problems.add(
                        "javac's doc comment for " + node.getKind() + " at offset " + start + " is '"
                        + abbreviate(expected) + "', the lexer's is " + (
                            actual == null ? "missing" : "'" + abbreviate(actual) + "'"
                        )
                    );
                }
            }
        }.scan(new TreePath(source.unit()), null);
        return problems.stream().findFirst();
    }

    /**
     * The marker-free text of the doc comment the lexer finds before a declaration, or {@code null}.
     *
     * @param text the text
     * @param comments the comments
     * @param declarationStart the offset where the declaration starts
     */
    static String attachedDoc(String text, List<Comment> comments, int declarationStart) {
        int anchor = declarationStart;

        for (int i = lastEndingBefore(comments, declarationStart); i >= 0; i--) {
            Comment comment = comments.get(i);

            if (!text.substring(comment.end(), anchor).isBlank()) {
                return null;
            }
            if (comment.kind() == Comment.Kind.DOC) {
                return CommentText.strip(comment);
            }
            if (comment.kind() == Comment.Kind.MARKDOWN) {
                return markdownRun(text, comments, i);
            }
            anchor = comment.start();
        }
        return null;
    }

    /**
     * The text of a run of {@code ///} lines that ends with a comment, as javac takes them as one documentation
     * comment.
     *
     * @param text the file's text
     * @param comments the lexer's comments
     * @param last the index of the run's last comment
     *
     * @return the run's text, without markers
     */
    private static String markdownRun(String text, List<Comment> comments, int last) {
        int first = last;

        while (first > 0) {
            Comment previous = comments.get(first - 1);
            String gap = text.substring(previous.end(), comments.get(first).start());

            if (previous.kind() != Comment.Kind.MARKDOWN || !gap.isBlank() || lineBreaks(gap) != 1) {
                break;
            }
            first--;
        }
        StringBuilder run = new StringBuilder();

        for (int i = first; i <= last; i++) {
            run.append(CommentText.strip(comments.get(i))).append('\n');
        }
        return run.toString();
    }

    /**
     * The last comment that ends at or before an offset.
     *
     * @param comments the comments, in order
     * @param offset the offset
     *
     * @return its index, or -1
     */
    private static int lastEndingBefore(List<Comment> comments, int offset) {
        int low = 0;
        int high = comments.size() - 1;
        int found = -1;

        while (low <= high) {
            int middle = (low + high) >>> 1;

            if (comments.get(middle).end() <= offset) {
                found = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found;
    }

    /**
     * The number of line breaks in a text.
     *
     * @param gap the text
     *
     * @return the count
     */
    private static int lineBreaks(String gap) {
        return gap.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1).length - 1;
    }

    /**
     * A text shortened for a message.
     *
     * @param text the text
     *
     * @return at most 60 characters
     */
    private static String abbreviate(String text) {
        return text.length() <= 60 ? text : text.substring(0, 57) + "...";
    }
}
