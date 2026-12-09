// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticListener;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Parses source text with the javac of the running JDK, without attribution or annotation processing.
 */
public final class Javac {

    /**
     * The JDK's compiler, which parses every file of the harness.
     */
    private static final JavaCompiler COMPILER = ToolProvider.getSystemJavaCompiler();

    // One file manager for all tasks; parsing reads no class files, so it holds no per-task state.
    /**
     * The file manager the parse tasks share.
     */
    private static final StandardJavaFileManager FILES = COMPILER.getStandardFileManager(
        null, Locale.ROOT, StandardCharsets.UTF_8
    );

    /**
     * Not instantiable: static members only.
     */
    private Javac() {
        // Static methods only.
    }

    /**
     * Parses text at a source level; the file name is used in diagnostics.
     *
     * @param text the text
     * @param level the source level
     * @param fileName the file's name, which tells a module declaration apart
     */
    public static ParsedSource parse(String text, int level, String fileName) {
        List<String> errors = new ArrayList<>();
        DiagnosticListener<JavaFileObject> listener = diagnostic -> {
            if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                errors.add(
                    diagnostic.getLineNumber() + ":" + diagnostic.getColumnNumber() + " " + diagnostic.getMessage(
                        Locale.ROOT
                    )
                );
            }
        };
        // -source, not --release: --release opens the JDK's ct.sym archive for every task and never closes it.
        // By default javac folds "a" + "b" into one literal spanning the operator and any comments between.
        List<String> options = List.of(
            "-source",
            Integer.toString(level),
            "-proc:none",
            "-Xlint:-options",
            "-XDallowStringFolding=false"
        );

        try {
            JavacTask task = (JavacTask) COMPILER.getTask(
                Writer.nullWriter(),
                FILES,
                listener,
                options,
                null,
                List.of(new StringSource(fileName, text))
            );
            CompilationUnitTree unit = task.parse().iterator().next();
            return new ParsedSource(text, unit, DocTrees.instance(task), errors);
        } catch (IOException | RuntimeException | StackOverflowError e) {
            errors.add("0:0 javac failed: " + e);
            return new ParsedSource(text, null, null, errors);
        }
    }

    /**
     * A source file held in memory, under the name javac reports.
     */
    private static final class StringSource extends SimpleJavaFileObject {

        private final String text;

        /**
         * Creates a source.
         *
         * @param fileName the file's name
         * @param text its text
         */
        StringSource(String fileName, String text) {
            super(URI.create("string:///" + fileName.replace(' ', '_')), Kind.SOURCE);
            this.text = text;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return text;
        }
    }
}
