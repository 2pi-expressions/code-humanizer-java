// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.net.URI;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import javax.tools.Diagnostic;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

/**
 * Recognizes comment text that is commented-out Java, so that comment reflow leaves it as written. Conservative
 * structural signals decide first: a row that ends a statement or opens or closes a block, or that begins with a
 * declaration, control or import keyword. Text with Java punctuation is then parsed by javac as a compilation unit,
 * as class members, as statements, and as an expression; any parse without errors marks it as code. When either test
 * is unsure, the text counts as code.
 */
final class CommentedCode {

    /**
     * A row that ends a statement or a block opening, or begins with a closing brace.
     */
    private static final Pattern STATEMENT = Pattern.compile("(?m)[;{]\\s*$|^\\s*}");

    /**
     * A row that begins with a keyword of a declaration, an import, or a statement, followed by what Java expects
     * there.
     */
    private static final Pattern KEYWORD_START = Pattern.compile(
        "(?m)^\\s*(?:(?:import|package)\\s+[\\w.]+(?:\\.\\*)?\\s*;?\\s*$"
        + "|(?:if|for|while|switch|synchronized|catch)\\s*\\("
        + "|(?:public|private|protected)\\s+(?:static\\s+|final\\s+|abstract\\s+)*[\\w<>\\[\\], ]+[\\s(]"
        + "|@[A-Z]\\w*(?:\\(|\\s*$))"
    );

    /**
     * Characters without which a long text cannot be a Java declaration, statement, or nontrivial expression.
     */
    private static final Pattern JAVA_PUNCTUATION = Pattern.compile("[;{}()=]");

    /**
     * The text around a fragment for each of the places Java code can stand in a file.
     */
    private static final List<String[]> WRAPPERS = List.of(
        new String[] { "", "" },
        new String[] { "class CommentedCode {\n", "\n}\n" },
        new String[] { "class CommentedCode { void m() {\n", "\n} }\n" },
        new String[] { "class CommentedCode { Object o = (\n", "\n); }\n" }
    );

    /**
     * The number of verdicts kept, enough for the comments that successive repair passes over one file ask about.
     */
    static final int REMEMBERED = 1024;

    /**
     * The verdicts on recent texts, the least recently asked dropped first. Successive repair passes ask about the same
     * comments again.
     */
    private static final Map<String, Boolean> VERDICTS = Collections.synchronizedMap(
        new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                return size() > REMEMBERED;
            }
        }
    );

    /**
     * Not instantiable: static members only.
     */
    private CommentedCode() {
        // Static members only.
    }

    /**
     * Whether a comment's text reads as Java code.
     *
     * @param text the text of a paragraph, its rows separated by line feeds, without comment markers or inline markup
     *
     * @return whether to keep the text as written
     */
    static boolean is(String text) {
        if (STATEMENT.matcher(text).find() || KEYWORD_START.matcher(text).find()) {
            return true;
        }
        if (!JAVA_PUNCTUATION.matcher(text).find()) {
            return false;
        }
        return VERDICTS.computeIfAbsent(text, CommentedCode::parses);
    }

    /**
     * Whether javac parses a fragment without errors in one of the places Java code can stand.
     *
     * @param text the fragment
     *
     * @return whether one of the parses succeeds
     */
    private static boolean parses(String text) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        for (String[] wrapper : WRAPPERS) {
            String source = wrapper[0] + text + wrapper[1];
            Set<Diagnostic.Kind> kinds = EnumSet.noneOf(Diagnostic.Kind.class);
            JavaFileObject file = new SimpleJavaFileObject(
                URI.create("string:///CommentedCode.java"), JavaFileObject.Kind.SOURCE
            ) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return source;
                }
            };
            JavacTask task = (JavacTask) compiler.getTask(
                Writer.nullWriter(),
                null,
                diagnostic -> kinds.add(diagnostic.getKind()),
                List.of("-proc:none", "-Xlint:none"),
                null,
                List.of(file)
            );
            try {
                task.parse();
            } catch (IOException e) {
                // Defensive path: The fragment is held in memory, so parsing reads no file. A compiler that reports
                // an I/O failure anyway is a defect that must not pass as a verdict on the text.
                throw new UncheckedIOException(e);
            }
            if (!kinds.contains(Diagnostic.Kind.ERROR)) {
                return true;
            }
        }
        return false;
    }
}
