package com.twopiexpressions.humanizer.java.conformance.corpus;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.TestPaths;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * The humanizer-self entry must list every Java source directory of the repository, in any source set.
 */
class HumanizerSelfCoverageTest {

    @Test
    void humanizerSelfListsEverySourceDirectory() throws IOException {
        Path repo = TestPaths.repoRoot();
        CorpusEntry self = (
            CorpusManifest.read(repo.resolve("conformance/corpus.txt"))
            .stream()
            .filter(entry -> entry.id().equals("humanizer-self"))
            .findFirst()
            .orElseThrow()
        );

        assertThat(new TreeSet<>(((Origin.Local) self.origin()).directories())).isEqualTo(sourceDirectories(repo));
    }

    private static Set<String> sourceDirectories(Path repo) throws IOException {
        Set<String> found = new TreeSet<>();

        Files.walkFileTree(
            repo,
            new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
                    String name = directory.getFileName().toString();

                    if (!directory.equals(repo) && (name.startsWith(".") || name.equals("build"))) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    String relative = repo.relativize(directory).toString().replace(File.separatorChar, '/');

                    if (relative.matches("(.*/)?src/[^/]+/java")) {
                        found.add(relative);
                    }
                    return FileVisitResult.CONTINUE;
                }
            }
        );
        return found;
    }
}
