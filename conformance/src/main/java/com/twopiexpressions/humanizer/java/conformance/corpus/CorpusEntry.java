package com.twopiexpressions.humanizer.java.conformance.corpus;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * One line of the corpus manifest.
 *
 * @param id the entry name used in paths and reports
 * @param tier the tier the entry belongs to
 * @param level the Java source level the entry is parsed at
 * @param style the entry's own layout style
 * @param origin where the sources come from
 */
public record CorpusEntry(String id, Tier tier, int level, Style style, Origin origin) {

    /**
     * A directory holding sources of an entry.
     *
     * @param name the name of the directory in output paths: empty for a Maven entry, the relative path for a local one
     * @param directory the directory
     */
    public record SourceRoot(String name, Path directory) {
    }

    /**
     * The directories holding this entry's sources.
     *
     * @param repoRoot the repository's root directory
     * @param corpusDir the directory the corpus is unpacked in
     */
    public List<SourceRoot> roots(Path repoRoot, Path corpusDir) {
        if (origin instanceof Origin.Local local) {
            List<SourceRoot> roots = new ArrayList<>();

            for (String directory : local.directories()) {
                roots.add(new SourceRoot(directory, repoRoot.resolve(directory)));
            }
            return roots;
        }
        return List.of(new SourceRoot("", corpusDir.resolve(id)));
    }
}
