// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.BreakTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ContinueTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LabeledStatementTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.ModuleTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.PrimitiveTypeTree;
import com.sun.source.tree.RequiresTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TypeParameterTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A depth-first serialization of a javac parse tree that is independent of layout and comments. It records node
 * kinds, names, operators, and modifiers, literals by their exact spelling, and text blocks by their value. A
 * statement body that is not a block is recorded as a block holding it. Parentheses around an expression are not
 * recorded: the tree's own shape records the grouping, so parentheses that repair adds around a whole expression or
 * around an operand never change it, while a regrouping such as {@code (a + b) * c} for {@code a + b * c} does. Some
 * differences do not change the program
 * and are not recorded: the case of a long literal's {@code L} suffix, an empty statement among the statements of a
 * block or a {@code case}, or among the declarations of a file, the order of the imports, and the order of a type's
 * methods and constructors.
 */
public final class CanonicalTree extends TreeScanner<Void, Void> {

    private final ParsedSource source;
    private final StringBuilder out = new StringBuilder();

    /**
     * Starts a serialization.
     *
     * @param source the parsed file, for the spelling of literals
     */
    private CanonicalTree(ParsedSource source) {
        this.source = source;
    }

    /**
     * The canonical form of a parsed source.
     *
     * @param source the source
     */
    public static String of(ParsedSource source) {
        CanonicalTree scanner = new CanonicalTree(source);
        scanner.scan(source.unit(), null);
        return scanner.out.toString();
    }

    @Override
    public Void scan(Tree tree, Void unused) {
        if (tree == null) {
            out.append('_');
            return null;
        }
        if (tree instanceof ParenthesizedTree parenthesized) {
            return scan(parenthesized.getExpression(), unused);
        }
        out.append('(').append(tree.getKind());
        String detail = detail(tree);

        if (!detail.isEmpty()) {
            out.append(' ').append(detail.length()).append(':').append(detail);
        }
        tree.accept(this, null);
        out.append(')');
        return null;
    }

    @Override
    public Void scan(Iterable<? extends Tree> trees, Void unused) {
        out.append('[');

        if (trees != null) {
            for (Tree tree : trees) {
                // Invariant: javac's parser builds its lists from the trees it reads and stores no null element.
                // A null element would need its own placeholder, as scan(Tree) writes for an absent tree.
                assert tree != null : "javac lists hold no null element";
                if (tree.getKind() == Tree.Kind.EMPTY_STATEMENT) {
                    continue;
                }
                scan(tree, null);
            }
        }
        out.append(']');
        return null;
    }

    /**
     * Imports as a set: their order does not change the program, so the canonical form sorts them, and a repair that
     * orders them keeps the tree the same.
     */
    @Override
    public Void visitCompilationUnit(CompilationUnitTree node, Void unused) {
        scan(node.getPackage(), null);
        List<String> imports = new ArrayList<>();
        for (Tree tree : node.getImports()) {
            int at = out.length();
            scan(tree, null);
            imports.add(out.substring(at));
            out.setLength(at);
        }
        Collections.sort(imports);
        out.append('[');
        imports.forEach(out::append);
        out.append(']');
        // javac 25 keeps a module declaration apart from the type declarations, so it is scanned here once.
        if (node.getModule() != null) {
            scan(node.getModule(), null);
        }
        scan(node.getTypeDecls(), null);
        return null;
    }

    /**
     * A type's methods and constructors as a set, after its other members in order: the order of methods does not
     * change the program, while the order of fields and initializers does.
     */
    @Override
    public Void visitClass(ClassTree node, Void unused) {
        scan(node.getModifiers(), null);
        scan(node.getTypeParameters(), null);
        scan(node.getExtendsClause(), null);
        scan(node.getImplementsClause(), null);
        scan(node.getPermitsClause(), null);
        out.append('[');
        List<String> methods = new ArrayList<>();
        for (Tree member : node.getMembers()) {
            // Invariant: javac's parser drops a semicolon among members and stores no null member, so a removed
            // stray semicolon leaves the members unchanged. Otherwise empty members would have to be skipped here.
            assert member != null && member.getKind() != Tree.Kind.EMPTY_STATEMENT : "javac keeps only declarations";
            if (member.getKind() == Tree.Kind.METHOD) {
                int at = out.length();
                scan(member, null);
                methods.add(out.substring(at));
                out.setLength(at);
                continue;
            }
            scan(member, null);
        }
        Collections.sort(methods);
        methods.forEach(out::append);
        out.append(']');
        return null;
    }

    @Override
    public Void visitIf(IfTree node, Void unused) {
        scan(node.getCondition(), null);
        scanBody(node.getThenStatement());
        scanBody(node.getElseStatement());
        return null;
    }

    @Override
    public Void visitForLoop(ForLoopTree node, Void unused) {
        scan(node.getInitializer(), null);
        scan(node.getCondition(), null);
        scan(node.getUpdate(), null);
        scanBody(node.getStatement());
        return null;
    }

    @Override
    public Void visitEnhancedForLoop(EnhancedForLoopTree node, Void unused) {
        scan(node.getVariable(), null);
        scan(node.getExpression(), null);
        scanBody(node.getStatement());
        return null;
    }

    @Override
    public Void visitWhileLoop(WhileLoopTree node, Void unused) {
        scan(node.getCondition(), null);
        scanBody(node.getStatement());
        return null;
    }

    @Override
    public Void visitDoWhileLoop(DoWhileLoopTree node, Void unused) {
        scanBody(node.getStatement());
        scan(node.getCondition(), null);
        return null;
    }

    /**
     * Records a statement body as a block holding it, so that bracing a body is not a change of the program.
     *
     * @param body the body
     */
    private void scanBody(StatementTree body) {
        if (body == null || body.getKind() == Tree.Kind.BLOCK) {
            scan(body, null);
            return;
        }
        if (body.getKind() == Tree.Kind.EMPTY_STATEMENT) {
            out.append("(BLOCK[])");
            return;
        }
        out.append("(BLOCK[");
        scan(body, null);
        out.append("])");
    }

    /**
     * A node's detail beyond its kind: names, operators, modifiers, literal spellings, and the like.
     *
     * @param tree the node
     *
     * @return the detail, or an empty string
     */
    private String detail(Tree tree) {
        return switch (tree) {
            case IdentifierTree t -> t.getName().toString();
            case MemberSelectTree t -> t.getIdentifier().toString();
            case MemberReferenceTree t -> t.getMode() + " " + t.getName();
            case MethodTree t -> t.getName().toString();
            case ClassTree t -> t.getSimpleName().toString();
            case VariableTree t -> t.getName().toString();
            case TypeParameterTree t -> t.getName().toString();
            case LabeledStatementTree t -> t.getLabel().toString();
            case BreakTree t -> String.valueOf(t.getLabel());
            case ContinueTree t -> String.valueOf(t.getLabel());
            case ModifiersTree t -> t.getFlags().toString();
            case PrimitiveTypeTree t -> t.getPrimitiveTypeKind().toString();
            case LiteralTree t -> literal(t);
            case ImportTree t -> (t.isStatic() ? "static" : "") + (t.isModule() ? "module" : "");
            case LambdaExpressionTree t -> t.getBodyKind().toString();
            case CaseTree t -> t.getCaseKind().toString();
            case ModuleTree t -> t.getModuleType().toString();
            case RequiresTree t -> (t.isStatic() ? "static " : "") + (t.isTransitive() ? "transitive" : "");
            case BlockTree t -> t.isStatic() ? "static" : "";
            default -> "";
        };
    }

    /**
     * A literal's spelling: exact from the source, a text block by its value, and a long literal's suffix in upper
     * case.
     *
     * @param tree the literal
     *
     * @return the spelling
     */
    private String literal(LiteralTree tree) {
        long start = source.start(tree);
        long end = source.end(tree);
        // Invariant: javac's parser records the start and end of every literal it reads, including those in enum
        // constant arguments. Without them the literal could only be compared by its value.
        assert start >= 0 && end > start : "javac positions every literal";
        String spelling = source.text().substring((int) start, (int) end);
        if (tree.getKind() == Tree.Kind.LONG_LITERAL && spelling.endsWith("l")) {
            spelling = spelling.substring(0, spelling.length() - 1) + "L";
        }
        return spelling.startsWith("\"\"\"") ? "text block " + tree.getValue() : spelling;
    }
}
