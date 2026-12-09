// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.transform;

import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.source.Comment;
import com.twopiexpressions.humanizer.java.conformance.source.LineEndings;
import com.twopiexpressions.humanizer.java.conformance.source.Span;
import com.twopiexpressions.humanizer.java.conformance.source.TextLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies one deliberate change to each file and names the invariant it must break. The change is the first
 * applicable mutation, starting at a position derived from the file's path. A run of this transform passes only if
 * every change is detected.
 */
public final class Mutate implements Transformer {

    /**
     * A mutation that an invariant must detect.
     *
     * @param name the mutation's name
     * @param breaks the invariant it should fail
     * @param apply what it does to a file, or empty when it does not apply
     */
    private record Mutation(String name, String breaks, Function<Prepared, Optional<String>> apply) {
    }

    /**
     * A decimal literal small enough to respell in hexadecimal.
     */
    private static final Pattern DECIMAL = Pattern.compile("[1-9][0-9]{0,8}");

    /**
     * A word in a comment.
     */
    private static final Pattern WORD = Pattern.compile("[A-Za-z0-9]+");

    /**
     * The mutations, tried in order until one applies to a file.
     */
    private static final List<Mutation> MUTATIONS = List.of(
        new Mutation("renameIdentifier", "I6", Mutate::renameIdentifier),
        new Mutation("swapOperator", "I6", Mutate::swapOperator),
        new Mutation("respellNumber", "I6", Mutate::respellNumber),
        new Mutation("dropCommentWord", "I7", Mutate::dropCommentWord),
        new Mutation("moveDocComment", "I7", Mutate::moveDocComment),
        new Mutation("changeLineEnding", "I5", Mutate::changeLineEnding),
        new Mutation("deleteSemicolon", "I2", Mutate::deleteSemicolon)
    );

    @Override
    public String id() {
        return "mutate";
    }

    @Override
    public TransformResult transform(SourceUnit unit) {
        Optional<Prepared> prepared = Prepared.of(unit);

        if (prepared.isEmpty()) {
            return TransformResult.unsupported(unit.bytes());
        }
        int first = Math.floorMod(unit.displayPath().hashCode(), MUTATIONS.size());

        for (int k = 0; k < MUTATIONS.size(); k++) {
            Mutation mutation = MUTATIONS.get((first + k) % MUTATIONS.size());
            Optional<String> text = mutation.apply().apply(prepared.get());

            if (text.isPresent()) {
                // Invariant: Every mutation inserts, removes, or replaces characters so that the length or a
                // character differs. An unchanged text would not be a mutation and should try the next one.
                assert !text.get().equals(prepared.get().text()) : "A mutation changes the text";
                byte[] output = prepared.get().source().withText(text.get()).encode();
                return TransformResult.mutated(output, mutation.breaks());
            }
        }
        return TransformResult.unchanged(unit.bytes());
    }

    /**
     * A mutation by name, for tests.
     *
     * @param name the name
     */
    static Function<Prepared, Optional<String>> mutation(String name) {
        return MUTATIONS.stream().filter(mutation -> mutation.name().equals(name)).findFirst().orElseThrow().apply();
    }

    /**
     * Renames the first identifier: I6 must fail.
     *
     * @param prepared the parsed file
     *
     * @return the new text, or empty
     */
    private static Optional<String> renameIdentifier(Prepared prepared) {
        return (
            first(
                prepared,
                IdentifierTree.class,
                identifier -> spelling(prepared, identifier).equals(identifier.getName().toString())
            )
            .map(identifier -> replace(prepared.text(), (int) prepared.parsed().end(identifier), 0, "Mut"))
        );
    }

    /**
     * Swaps the first binary operator for another: I6 must fail.
     *
     * @param prepared the parsed file
     *
     * @return the new text, or empty
     */
    private static Optional<String> swapOperator(Prepared prepared) {
        return first(prepared, BinaryTree.class, binary -> operatorOffset(prepared, binary) >= 0).map(binary -> {
            String replacement = binary.getKind() == Tree.Kind.PLUS ? "-" : "+";
            return replace(prepared.text(), operatorOffset(prepared, binary), 1, replacement);
        });
    }

    /**
     * Respells the first decimal literal in hexadecimal: I6 must fail, since literals are compared by their spelling.
     *
     * @param prepared the parsed file
     *
     * @return the new text, or empty
     */
    private static Optional<String> respellNumber(Prepared prepared) {
        Predicate<LiteralTree> decimal = literal -> literal.getKind() == Tree.Kind.INT_LITERAL && DECIMAL.matcher(
            spelling(prepared, literal)
        ).matches();
        return first(prepared, LiteralTree.class, decimal).map(literal -> {
            String spelling = spelling(prepared, literal);
            String hexadecimal = "0x" + Integer.toHexString(Integer.parseInt(spelling));
            return replace(prepared.text(), (int) prepared.parsed().start(literal), spelling.length(), hexadecimal);
        });
    }

    /**
     * Drops a word from a comment: I7 must fail.
     *
     * @param prepared the parsed file
     *
     * @return the new text, or empty
     */
    private static Optional<String> dropCommentWord(Prepared prepared) {
        String text = prepared.text();

        for (Comment comment : prepared.lexed().comments()) {
            String raw = text.substring(comment.start(), comment.end());
            Matcher word = WORD.matcher(raw);

            if (raw.contains("\\u") || !word.find(2)) {
                continue;
            }
            String mutated = raw.substring(0, word.start()) + raw.substring(word.end());
            boolean traditional = comment.kind() == Comment.Kind.BLOCK || comment.kind() == Comment.Kind.DOC;

            if (traditional && mutated.indexOf("*/") != mutated.length() - 2) {
                continue;
            }
            return Optional.of(replace(text, comment.start(), raw.length(), mutated));
        }
        return Optional.empty();
    }

    /**
     * Moves a documentation comment to another declaration: I7 must fail.
     *
     * @param prepared the parsed file
     *
     * @return the new text, or empty
     */
    private static Optional<String> moveDocComment(Prepared prepared) {
        Optional<Comment> doc = prepared.lexed().comments().stream().filter(
            comment -> comment.kind() == Comment.Kind.DOC
        ).findFirst();

        if (doc.isEmpty()) {
            return Optional.empty();
        }
        Comment comment = doc.get();
        List<Tree> targets = new ArrayList<>();

        new TreePathScanner<Void, Void>() {
            @Override
            public Void visitClass(ClassTree node, Void unused) {
                for (Tree member : node.getMembers()) {
                    boolean candidate = member instanceof MethodTree || member instanceof ClassTree;
                    long start = prepared.parsed().start(member);
                    TreePath path = new TreePath(getCurrentPath(), member);

                    if (
                        targets.isEmpty() && candidate && start > comment.end()
                        && prepared.parsed().trees().getDocComment(path) == null
                    ) {
                        targets.add(member);
                    }
                }
                return super.visitClass(node, unused);
            }
        }.scan(new TreePath(prepared.parsed().unit()), null);

        if (targets.isEmpty()) {
            return Optional.empty();
        }
        int at = (int) prepared.parsed().start(targets.getFirst());
        String moved = prepared.text().substring(comment.start(), comment.end());
        List<TextEdit> edits = List.of(
            new TextEdit(comment.start(), comment.end(), ""), new TextEdit(at, at, moved + " ")
        );
        return Optional.of(TextEdit.apply(prepared.text(), edits));
    }

    /**
     * Changes the first line ending: I5 must fail.
     *
     * @param prepared the parsed file
     *
     * @return the new text, or empty
     */
    private static Optional<String> changeLineEnding(Prepared prepared) {
        String text = prepared.text();

        if (!LineEndings.of(text).uniform()) {
            return Optional.empty();
        }
        TextLine first = TextLine.split(text).getFirst();
        String terminator = first.terminator(text);
        // Invariant: A uniform text has exactly one line-ending style, so it has a terminator, and its first line
        // ends with one. Otherwise there would be no line ending to change.
        assert !terminator.isEmpty() : "A uniform text's first line ends with a terminator";
        String replacement = terminator.equals("\n") ? "\r\n" : "\n";
        return Optional.of(replace(text, first.contentEnd(), terminator.length(), replacement));
    }

    /**
     * Deletes a semicolon: I2 must fail.
     *
     * @param prepared the parsed file
     *
     * @return the new text, or empty
     */
    private static Optional<String> deleteSemicolon(Prepared prepared) {
        Predicate<ExpressionStatementTree> endsWithSemicolon = statement -> prepared.text().charAt(
            (int) prepared.parsed().end(statement) - 1
        ) == ';';
        return (
            first(prepared, ExpressionStatementTree.class, endsWithSemicolon)
            .map(statement -> replace(prepared.text(), (int) prepared.parsed().end(statement) - 1, 1, ""))
        );
    }

    /**
     * The offset of a binary operator.
     *
     * @param prepared the parsed file
     * @param binary the operator's tree
     *
     * @return the offset, or -1
     */
    private static int operatorOffset(Prepared prepared, BinaryTree binary) {
        if (binary.getKind() != Tree.Kind.PLUS && binary.getKind() != Tree.Kind.MINUS) {
            return -1;
        }
        long from = prepared.parsed().end(binary.getLeftOperand());
        long to = prepared.parsed().start(binary.getRightOperand());
        // Invariant: javac positions both operands of a binary expression it parsed, and the operator lies between
        // them. Without that gap there would be no operator to swap.
        assert from >= 0 && to > from : "A parsed operator lies between its operands";
        char operator = binary.getKind() == Tree.Kind.PLUS ? '+' : '-';

        for (int i = (int) from; i < to; i++) {
            if (prepared.text().charAt(i) == operator && Span.containing(prepared.lexed().comments(), i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The first tree of a type that a predicate accepts, in scan order.
     *
     * @param prepared the parsed file
     * @param type the tree type
     * @param accept the predicate
     * @param <T> the tree type
     *
     * @return the tree, or empty
     */
    private static <T extends Tree> Optional<T> first(Prepared prepared, Class<T> type, Predicate<T> accept) {
        List<T> found = new ArrayList<>();

        new TreeScanner<Void, Void>() {
            @Override
            public Void scan(Tree tree, Void unused) {
                if (!found.isEmpty() || tree == null) {
                    return null;
                }
                if (type.isInstance(tree) && hasRange(prepared, tree) && accept.test(type.cast(tree))) {
                    found.add(type.cast(tree));
                    return null;
                }
                return super.scan(tree, unused);
            }
        }.scan(prepared.parsed().unit(), null);
        return found.stream().findFirst();
    }

    /**
     * Whether a tree has a source range.
     *
     * @param prepared the parsed file
     * @param tree the tree
     *
     * @return whether it does
     */
    private static boolean hasRange(Prepared prepared, Tree tree) {
        // Invariant: The kinds the mutations look for, identifiers, binaries, literals, and expression statements,
        // always have a start. Only the identifier javac adds for an enum constant's constructor call has no end.
        assert prepared.parsed().start(tree) >= 0 : "javac positions the trees the mutations select";
        return prepared.parsed().end(tree) > prepared.parsed().start(tree);
    }

    /**
     * A tree's source text.
     *
     * @param prepared the parsed file
     * @param tree the tree
     *
     * @return its text
     */
    private static String spelling(Prepared prepared, Tree tree) {
        return prepared.text().substring((int) prepared.parsed().start(tree), (int) prepared.parsed().end(tree));
    }

    /**
     * Text with a range replaced.
     *
     * @param text the text
     * @param start the range's start
     * @param length the range's length
     * @param replacement the new text
     *
     * @return the new text
     */
    private static String replace(String text, int start, int length, String replacement) {
        return text.substring(0, start) + replacement + text.substring(start + length);
    }
}
