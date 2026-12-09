// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.annotations.processing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Compiles small sources with the processor, as a consuming build does, and checks which reasons fail compilation.
 */
class PackageAccessReasonProcessorTest {
    @TempDir
    Path directory;

    @ParameterizedTest
    @ValueSource(strings = { "", " ", "\\t\\n", "\\u2003" })
    void refusesABlankReason(String reason) throws IOException {
        List<String> errors = compile(reason);

        assertThat(errors).singleElement().asString().startsWith("@PackageAccess reason is blank");
    }

    @ParameterizedTest
    @ValueSource(strings = { "The parser and its tests in this package share the token table." })
    void acceptsAReasonEvenUnderStrictLinting(String reason) throws IOException {
        assertThat(compile(reason)).isEmpty();
        Path binary = directory.resolve("classes/example/Sample.class");
        String classFile = Files.readString(binary, StandardCharsets.ISO_8859_1);
        assertThat(classFile).doesNotContain("PackageAccess", reason);
    }

    /**
     * Compiles one class whose package-access method carries the reason, beside an unrelated annotation that no
     * processor claims, with every lint warning but the processing one treated as an error, as 2π builds compile.
     *
     * @param reason the reason's text, written into the source as a Java string literal's content
     *
     * @return the compiler's errors and warnings
     *
     * @throws IOException when the source cannot be written
     */
    private List<String> compile(String reason) throws IOException {
        Path source = directory.resolve("example/Sample.java");
        Files.createDirectories(source.getParent());
        Files.write(
            source,
            Arrays.asList(
                "package example;",
                "import com.twopiexpressions.humanizer.java.annotations.PackageAccess;",
                "@javax.annotation.processing.Generated(\"example\")",
                "class Sample {",
                "    @SuppressWarnings(\"unused\")",
                "    @PackageAccess(reason = \"" + reason + "\")",
                "    void shared() { }",
                "}"
            ),
            StandardCharsets.UTF_8
        );
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        String classPath = System.getProperty("java.class.path");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (
            StandardJavaFileManager files = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)
        ) {
            JavaCompiler.CompilationTask task = compiler.getTask(
                null,
                files,
                diagnostics,
                Arrays.asList(
                    "-Xlint:all",
                    "-Xlint:-processing",
                    "-Werror",
                    "-classpath",     classPath,
                    "-processorpath", classPath,
                    "-d",             directory.resolve("classes").toString()
                ),
                null,
                files.getJavaFileObjects(source.toFile())
            );
            task.call();
        }
        return (
            diagnostics.getDiagnostics().stream()
            .filter(
                diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR
                || diagnostic.getKind() == Diagnostic.Kind.WARNING
            )
            .map(diagnostic -> diagnostic.getMessage(null))
            .collect(Collectors.toList())
        );
    }
}
