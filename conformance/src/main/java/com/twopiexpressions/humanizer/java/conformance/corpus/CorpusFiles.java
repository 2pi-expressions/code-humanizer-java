package com.twopiexpressions.humanizer.java.conformance.corpus;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Lists the Java files of a corpus entry.
 */
public final class CorpusFiles {

    /**
     * Not instantiable: static members only.
     */
    private CorpusFiles() {
        // Static methods only.
    }

    /**
     * Reads every {@code .java} file of an entry, root by root and in path order within each root. A
     * {@code module-info.java} is parsed at least at level 9.
     *
     * @param entry the corpus entry
     * @param repoRoot the repository's root directory
     * @param corpusDir the directory the corpus is unpacked in
     *
     * @throws IOException when a file cannot be read or written
     */
    public static List<SourceUnit> list(CorpusEntry entry, Path repoRoot, Path corpusDir) throws IOException {
        List<SourceUnit> units = new ArrayList<>();

        for (CorpusEntry.SourceRoot root : entry.roots(repoRoot, corpusDir)) {
            if (!Files.isDirectory(root.directory())) {
                throw new IOException("Missing source directory of entry " + entry.id() + ": " + root.directory());
            }
            for (Path relative : javaFiles(root.directory())) {
                boolean moduleInfo = relative.getFileName().toString().equals("module-info.java");
                int level = moduleInfo ? Math.max(entry.level(), 9) : entry.level();
                byte[] bytes = Files.readAllBytes(root.directory().resolve(relative));
                units.add(
                    new SourceUnit(entry.id(), root.name(), root.directory(), relative, bytes, level, entry.style())
                );
            }
        }
        return units;
    }

    /**
     * The Java files under a directory, sorted.
     *
     * @param directory the directory
     *
     * @return the files
     *
     * @throws IOException when it cannot be read
     */
    private static List<Path> javaFiles(Path directory) throws IOException {
        try (Stream<Path> walk = Files.walk(directory)) {
            return (
                walk
                .filter(path -> path.toString().endsWith(".java") && Files.isRegularFile(path))
                .map(directory::relativize)
                .sorted(Comparator.comparing(path -> path.toString().replace(File.separatorChar, '/')))
                .toList()
            );
        }
    }
}
