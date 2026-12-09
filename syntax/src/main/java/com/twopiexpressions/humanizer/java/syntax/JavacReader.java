// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.DocTrees;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * Parses text with the javac of the running JDK, without a class path and without attribution.
 */
final class JavacReader {

    /**
     * A parse.
     *
     * @param unit the compilation unit, or null when javac reports errors
     * @param positions the positions of its trees, or null when javac reports errors
     * @param docs the documentation parser and its source positions, or null when javac reports errors
     * @param level the source level it was parsed at
     * @param errors javac's errors with source positions
     */
    record Parsed(
        CompilationUnitTree unit, SourcePositions positions, DocTrees docs, int level, List<Outcome.Diagnostic> errors
    ) {
    }

    /**
     * A module declaration needs at least this level, even in a project whose other files use a lower one.
     */
    static final int MODULES_LEVEL = 9;

    /**
     * The file name of a module declaration, which javac reads only at level 9 or later.
     */
    private static final String MODULE_INFO = "module-info.java";

    /**
     * By default javac's parser folds a concatenation of string literals, such as {@code "a" + "b"}, into one literal
     * whose span covers the whole concatenation. The layer would then see the operators, line breaks, and comments
     * between the literals as part of one token. This option keeps the concatenation as javac's tree of it.
     */
    static final String NO_STRING_FOLDING = "-XDallowStringFolding=false";

    /**
     * The oldest source level javac 25 parses, tried when the running JDK's level fails.
     */
    static final int OLDEST_LEVEL = 8;

    /**
     * Not instantiable: static members only.
     */
    private JavacReader() {
        // Static methods only.
    }

    /**
     * Parses at the given level. Without one, parses at the running JDK's level and, when that fails, at level 8,
     * because code written for Java 8 may use names that later became keywords.
     *
     * @param text the file's text
     * @param fileName the file's name, which tells a module declaration apart
     * @param level the source level, or empty for the running JDK's
     *
     * @return the parsed tree with its positions and the level used
     */
    static Parsed parse(String text, String fileName, OptionalInt level) {
        if (level.isPresent()) {
            return parseAt(
                text,
                fileName,
                fileName.equals(MODULE_INFO) ? Math.max(level.getAsInt(), MODULES_LEVEL) : level.getAsInt()
            );
        }
        Parsed current = parseAt(text, fileName, Runtime.version().feature());

        if (current.errors().isEmpty()) {
            return current;
        }
        Parsed oldest = parseAt(text, fileName, OLDEST_LEVEL);
        return oldest.errors().isEmpty() ? oldest : current;
    }

    /**
     * Parses at one level, with string folding off so that each string literal keeps its own tree, and without
     * annotation processing.
     *
     * @param text the file's text
     * @param fileName the file's name
     * @param level the source level
     *
     * @return the parse
     */
    private static Parsed parseAt(String text, String fileName, int level) {
        List<Outcome.Diagnostic> errors = new ArrayList<>();
        JavaFileObject file = new SimpleJavaFileObject(uri(fileName), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return text;
            }
        };
        // -source, not --release: --release opens the JDK's ct.sym archive for every task and never closes it.
        List<String> options = List.of(
            "-source", Integer.toString(level), "-proc:none", "-Xlint:-options", NO_STRING_FOLDING
        );
        JavacTask task = (JavacTask) ToolProvider.getSystemJavaCompiler().getTask(
            Writer.nullWriter(),
            null,
            diagnostic -> {
                if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                    int offset = (int) diagnostic.getPosition();
                    String message = diagnostic.getMessage(Locale.ROOT);
                    if (offset < 0) {
                        errors.add(new Outcome.Diagnostic(1, 1, null, message));
                    } else {
                        errors.add(Syntax.diagnostic(text, offset, message));
                    }
                }
            },
            options,
            null,
            List.of(file)
        );
        Iterator<? extends CompilationUnitTree> units;

        try {
            units = task.parse().iterator();
        } catch (IOException e) {
            // Defensive path: The in-memory parse normally needs no source I/O. Propagate a compiler I/O failure.
            throw new UncheckedIOException(e);
        }
        if (!errors.isEmpty()) {
            return new Parsed(null, null, null, level, List.copyOf(errors));
        }
        DocTrees docs = DocTrees.instance(task);
        return new Parsed(units.next(), docs.getSourcePositions(), docs, level, List.of());
    }

    /**
     * The URI javac's file object reports, built from the file name so that diagnostics name the file.
     *
     * @param fileName the file's name
     *
     * @return the URI
     */
    private static URI uri(String fileName) {
        try {
            return new URI("string", null, "/" + fileName, null);
        } catch (URISyntaxException e) {
            // Defensive path (expected): Normal file names form valid URIs. The public API also accepts a slash that
            // yields an empty authority.
            throw new IllegalArgumentException("Not a usable file name: " + fileName, e);
        }
    }
}
