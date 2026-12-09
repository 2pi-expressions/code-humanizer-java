// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The doc comment of each declaration, as javac attaches it. A declaration is keyed by its enclosing declarations,
 * kind, name, parameter types as spelled, and its position among declarations with the same key.
 */
public final class DocComments extends TreePathScanner<Void, String> {

    private final ParsedSource source;
    private final Map<String, String> docs = new TreeMap<>();
    private final Map<String, Integer> seen = new HashMap<>();

    /**
     * Starts collecting a file's documentation comments.
     *
     * @param source the parsed file
     */
    private DocComments(ParsedSource source) {
        this.source = source;
    }

    /**
     * Declaration keys mapped to collapsed doc comment text, for documented declarations only.
     *
     * @param source the source
     */
    public static Map<String, String> of(ParsedSource source) {
        DocComments scanner = new DocComments(source);
        scanner.scan(new TreePath(source.unit()), "");
        return scanner.docs;
    }

    @Override
    public Void visitClass(ClassTree node, String parent) {
        return super.visitClass(node, declare(parent, "class " + node.getSimpleName()));
    }

    @Override
    public Void visitMethod(MethodTree node, String parent) {
        String parameters = (
            node.getParameters()
            .stream()
            .map(parameter -> String.valueOf(parameter.getType()))
            .collect(Collectors.joining(","))
        );
        return super.visitMethod(node, declare(parent, "method " + node.getName() + "(" + parameters + ")"));
    }

    @Override
    public Void visitVariable(VariableTree node, String parent) {
        return super.visitVariable(node, declare(parent, "variable " + node.getName()));
    }

    /**
     * Names a declaration by its path, kind, name, and position among its namesakes, and records its documentation
     * comment.
     *
     * @param parent the enclosing declaration's key
     * @param name the declaration's kind and name
     *
     * @return the declaration's key
     */
    private String declare(String parent, String name) {
        String base = parent + "/" + name;
        String key = base + "#" + seen.merge(base, 1, Integer::sum);
        String doc = source.trees().getDocComment(getCurrentPath());

        if (doc != null) {
            docs.put(key, CommentText.collapse(doc));
        }
        return key;
    }
}
