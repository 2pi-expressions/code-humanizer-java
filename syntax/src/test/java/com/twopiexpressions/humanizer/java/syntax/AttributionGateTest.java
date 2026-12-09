// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePath;
import com.sun.source.util.Trees;
import com.twopiexpressions.humanizer.java.annotations.DoNotImportNestedTypes;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Gate "type attribution": javac resolves the import-policy annotations by type, from source and from a jar, when a
 * class path is given. Formatting needs no types; the annotation-aware import slice does.
 */
class AttributionGateTest {

    private static final Path FIXTURES = Path.of("src/test/fixtures/attribution");

    private static final String CONTAINER_POLICY = (
        "com.twopiexpressions.humanizer.java.annotations.DoNotImportNestedTypes"
    );

    private static final String MEMBER_POLICY = "com.twopiexpressions.humanizer.java.annotations.DoNotImportNestedType";

    @TempDir
    Path temp;

    @Test
    void resolvesThePolicyFromSource() throws Exception {
        List<Path> sources = new ArrayList<>(library());
        sources.add(FIXTURES.resolve("app/Use.java"));

        assertPolicies(sources, List.of(annotations()));
    }

    @Test
    void resolvesThePolicyFromACompiledJar() throws Exception {
        assertPolicies(List.of(FIXTURES.resolve("app/Use.java")), List.of(annotations(), compiledLibrary()));
    }

    private static void assertPolicies(List<Path> sources, List<Path> classPath) throws IOException {
        Map<String, String> policies = new LinkedHashMap<>();
        Map<String, List<String>> containerAnnotations = new LinkedHashMap<>();
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();

        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            List<String> options = List.of("-proc:none", "-classpath", join(classPath));
            JavacTask task = (JavacTask) compiler.getTask(
                null, files, null, options, null, files.getJavaFileObjectsFromPaths(sources)
            );
            List<CompilationUnitTree> units = new ArrayList<>();
            task.parse().forEach(units::add);
            task.analyze();
            Trees trees = Trees.instance(task);

            for (CompilationUnitTree unit : units) {
                if (!unit.getSourceFile().getName().replace('\\', '/').endsWith("app/Use.java")) {
                    continue;
                }
                for (ImportTree imported : unit.getImports()) {
                    Element element = trees.getElement(TreePath.getPath(unit, imported.getQualifiedIdentifier()));
                    TypeElement type = (TypeElement) element;
                    String name = type.getQualifiedName().toString();
                    policies.put(name, policy(type));
                    Element container = type.getEnclosingElement();
                    containerAnnotations.put(
                        name, container.getKind() == ElementKind.PACKAGE ? List.of() : names(container)
                    );
                }
            }
        }
        assertThat(policies).containsExactly(
            entry("lib.Decoy.Nested", "none"),
            entry("lib.Referent.Ref", "container"),
            entry("lib.Single.Inner", "member")
        );
        assertThat(containerAnnotations.get("lib.Decoy.Nested")).containsExactly("other.DoNotImportNestedTypes");
    }

    private static String policy(TypeElement type) {
        if (names(type).contains(MEMBER_POLICY)) {
            return "member";
        }
        Element container = type.getEnclosingElement();
        if (container.getKind() != ElementKind.PACKAGE && names(container).contains(CONTAINER_POLICY)) {
            return "container";
        }
        return "none";
    }

    private static List<String> names(Element element) {
        List<String> names = new ArrayList<>();
        for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
            names.add(((TypeElement) mirror.getAnnotationType().asElement()).getQualifiedName().toString());
        }
        return names;
    }

    private static String join(List<Path> paths) {
        List<String> parts = new ArrayList<>();
        for (Path path : paths) {
            parts.add(path.toString());
        }
        return String.join(java.io.File.pathSeparator, parts);
    }

    private static Path annotations() throws URISyntaxException {
        return Path.of(DoNotImportNestedTypes.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    private static List<Path> library() throws IOException {
        try (Stream<Path> walk = Files.walk(FIXTURES)) {
            return walk.filter(
                path -> path.toString().endsWith(".java") && !path.startsWith(FIXTURES.resolve("app"))
            ).sorted().toList();
        }
    }

    private Path compiledLibrary() throws Exception {
        Path classes = Files.createDirectories(temp.resolve("classes"));
        List<String> arguments = new ArrayList<>(
            List.of("--release", "17", "-proc:none", "-d", classes.toString(), "-cp", annotations().toString())
        );
        for (Path file : library()) {
            arguments.add(file.toString());
        }
        assertThat(
            ToolProvider.getSystemJavaCompiler().run(null, null, null, arguments.toArray(String[]::new))
        ).isZero();
        Path jar = temp.resolve("lib.jar");
        try (
            OutputStream out = Files.newOutputStream(jar);
            JarOutputStream archive = new JarOutputStream(out);
            Stream<Path> walk = Files.walk(
                classes
            )
        ) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                archive.putNextEntry(new JarEntry(classes.relativize(file).toString().replace('\\', '/')));
                archive.write(Files.readAllBytes(file));
                archive.closeEntry();
            }
        }
        return jar;
    }
}
