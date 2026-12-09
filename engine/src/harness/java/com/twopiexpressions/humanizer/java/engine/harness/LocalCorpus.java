// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.harness;

import com.twopiexpressions.humanizer.java.conformance.corpus.SourceUnit;
import com.twopiexpressions.humanizer.java.conformance.corpus.Style;
import com.twopiexpressions.humanizer.java.conformance.invariant.Invariants;
import com.twopiexpressions.humanizer.java.conformance.source.JavaSource;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.transform.Application;
import com.twopiexpressions.humanizer.java.conformance.transform.TransformResult;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Exercises the repair invariants over a private list of Java source trees and emits aggregate evidence only.
 */
public final class LocalCorpus extends SimpleFileVisitor<Path> {

    /**
     * Conventional output and workspace directories to skip outside authored source.
     */
    private static final Set<String> OUTPUT_DIRECTORIES = Set.of("build", "generated", "out", "shared", "target");

    /**
     * Repair implementation shared with the retained conformance runs.
     */
    private final HumanizerRepair repair = new HumanizerRepair();

    /**
     * Java files read from the selected roots.
     */
    private long files;

    /**
     * Physical input lines in all files read.
     */
    private long lines;

    /**
     * Inputs outside the local run's UTF-8 javac parsing boundary.
     */
    private long skipped;

    /**
     * Successfully repaired files whose bytes changed in memory.
     */
    private long changed;

    /**
     * Parsed files with an unsupported repair or a failed invariant.
     */
    private long failed;

    /**
     * Gives each corpus run fresh aggregate counts.
     */
    private LocalCorpus() {
    }

    /**
     * Takes the local roots list and the aggregate report destination.
     *
     * @param args roots list and report path
     *
     * @throws IOException when the report cannot be written
     */
    public static void main(final String[] args) throws IOException {
        final Path list = Path.of(args[0]).toAbsolutePath();
        final Path report = Path.of(args[1]);
        final List<Path> roots;
        final LocalCorpus corpus = new LocalCorpus();
        try {
            roots = readRoots(list);
            for (final Path root : roots) {
                Files.walkFileTree(root, corpus);
            }
        } catch (IOException | IllegalArgumentException e) {
            // Paths and source can be private. Leave the underlying failure out of logs and coverage evidence.
            throw new IllegalStateException("Check that the local corpus roots are valid and readable.");
        }
        if (corpus.files == 0) {
            throw new IllegalStateException("The local corpus contained no Java source files.");
        }
        final String summary = """
            ## Additional local Java corpus

            | Projects | Java files | Physical lines | Skipped inputs | Repaired in memory | Invariant failures |
            | ---: | ---: | ---: | ---: | ---: | ---: |
            | %d | %d | %d | %d | %d | %d |
            """.formatted(roots.size(), corpus.files, corpus.lines, corpus.skipped, corpus.changed, corpus.failed);
        Files.createDirectories(report.getParent());
        Files.writeString(report, summary);
        System.out.print(summary);
        if (corpus.failed > 0) {
            throw new IllegalStateException("Local Java corpus found a refusal or repair failure on parsed input.");
        }
    }

    /**
     * Reads and canonicalizes the chosen project roots, collapsing overlapping selections.
     *
     * @param list private root list
     *
     * @return distinct nonoverlapping roots
     *
     * @throws IOException when a root or the list cannot be read
     */
    private static List<Path> readRoots(final Path list) throws IOException {
        final Set<Path> distinct = new LinkedHashSet<>();
        for (final String line : Files.readAllLines(list)) {
            final String value = line.strip();
            if (value.isEmpty() || value.startsWith("#")) {
                continue;
            }
            final Path path = (
                value.startsWith("~/")
                ? Path.of(System.getProperty("user.home")).resolve(value.substring(2))
                : list.getParent().resolve(value)
            );
            final Path root = path.toRealPath();
            if (!Files.isDirectory(root) || root.getParent() == null) {
                throw new IllegalArgumentException("Invalid local corpus root");
            }
            for (final Path segment : root) {
                if (segment.toString().equals(".local") || segment.toString().equals(".git")) {
                    throw new IllegalArgumentException("Excluded local corpus root");
                }
            }
            distinct.add(root);
        }
        final List<Path> ordered = distinct.stream().sorted(Comparator.comparingInt(Path::getNameCount)).toList();
        return ordered.stream().filter(root -> ordered.stream().noneMatch(
            other ->
            !root.equals(other) && root.startsWith(other)
        )).toList();
    }

    /**
     * Skips hidden directories and conventional output trees during the read-only walk.
     */
    @Override
    public FileVisitResult preVisitDirectory(final Path directory, final BasicFileAttributes attributes) {
        final String name = directory.getFileName().toString();
        return (
            name.startsWith(".") || OUTPUT_DIRECTORIES.contains(name) && !underSource(directory)
            ? FileVisitResult.SKIP_SUBTREE
            : FileVisitResult.CONTINUE
        );
    }

    /**
     * Retains named Java packages such as `build` below a source tree.
     *
     * @param directory candidate directory
     *
     * @return whether the path belongs to a source tree
     */
    private static boolean underSource(final Path directory) {
        for (final Path segment : directory) {
            if (segment.toString().equals("src")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Examines regular Java source files and leaves other entries untouched.
     */
    @Override
    public FileVisitResult visitFile(final Path file, final BasicFileAttributes attributes) throws IOException {
        if (attributes.isRegularFile() && file.getFileName().toString().endsWith(".java")) {
            examine(file);
        }
        return FileVisitResult.CONTINUE;
    }

    /**
     * Checks a parsed source's repair and accumulates only counts.
     *
     * @param file Java source to read
     *
     * @throws IOException when the file cannot be read
     */
    private void examine(final Path file) throws IOException {
        files++;
        final byte[] bytes = Files.readAllBytes(file);
        final String text = JavaSource.decode(bytes).text();
        lines += text.lines().count();
        final Path name = file.getFileName();
        final int level = Runtime.version().feature();
        final var parsed = Javac.parse(text, level, name.toString());
        if (!JavaSource.isValidUtf8(bytes) || !parsed.parsed()) {
            skipped++;
            return;
        }
        final SourceUnit input = new SourceUnit("local", "", file.getParent(), name, bytes, level, Style.HUMANE);
        final Application first = Application.of(repair, input);
        if (first.result() == null || first.result().status() == TransformResult.Status.UNSUPPORTED) {
            failed++;
            return;
        }
        final SourceUnit output = input.withContent(input.root(), first.result().output());
        final Application second = Application.of(repair, output);
        if (Invariants.evaluate(input, parsed, first, second).failures().isEmpty()) {
            if (first.result().status() == TransformResult.Status.CHANGED) {
                changed++;
            }
        } else {
            failed++;
        }
    }
}
