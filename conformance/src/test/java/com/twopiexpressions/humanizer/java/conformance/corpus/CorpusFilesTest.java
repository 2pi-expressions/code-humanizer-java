package com.twopiexpressions.humanizer.java.conformance.corpus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CorpusFilesTest {

    @TempDir
    Path temp;

    @Test
    void listsJavaFilesOfAMavenEntryInPathOrder() throws IOException {
        Path root = temp.resolve("corpus/x");
        write(root.resolve("b/B.java"), "class B {}");
        write(root.resolve("a/A.java"), "class A {}");
        write(root.resolve("module-info.java"), "module x {}");
        write(root.resolve("a/notes.txt"), "not Java");
        CorpusEntry entry = new CorpusEntry("x", Tier.CORE, 8, Style.HUMANE, new Origin.Maven("g:x:1"));

        List<SourceUnit> units = CorpusFiles.list(entry, temp, temp.resolve("corpus"));

        assertThat(units).extracting(SourceUnit::displayPath).containsExactly(
            "a/A.java", "b/B.java", "module-info.java"
        );
        assertThat(units).extracting(SourceUnit::sourceLevel).containsExactly(8, 8, 9);
        assertThat(units.getFirst().bytes()).asString().isEqualTo("class A {}");
        assertThat(units.getFirst().path()).isEqualTo(root.resolve("a/A.java"));
    }

    @Test
    void namesTheRootsOfALocalEntry() throws IOException {
        write(temp.resolve("one/src/P.java"), "class P {}");
        write(temp.resolve("two/src/Q.java"), "class Q {}");
        CorpusEntry entry = new CorpusEntry(
            "local",
            Tier.CORE,
            25,
            Style.HUMANE,
            new Origin.Local(List.of("one/src", "two/src"))
        );

        List<SourceUnit> units = CorpusFiles.list(entry, temp, temp.resolve("corpus"));

        assertThat(units).extracting(SourceUnit::displayPath).containsExactly("one/src/P.java", "two/src/Q.java");
        assertThat(units).extracting(SourceUnit::rootName).containsExactly("one/src", "two/src");
    }

    @Test
    void reportsAMissingRootAndIgnoresADirectoryNamedLikeASource() throws IOException {
        Path corpus = temp.resolve("corpus");
        CorpusEntry entry = new CorpusEntry("sample", Tier.CORE, 25, Style.HUMANE, new Origin.Maven("g:sample:1"));

        assertThatThrownBy(() -> CorpusFiles.list(entry, temp, corpus)).isInstanceOf(IOException.class)
        .hasMessageContainingAll("sample", corpus.resolve("sample").toString());

        Path directory = Files.createDirectories(corpus.resolve("sample/Fake.java"));
        assertThat(CorpusFiles.list(entry, temp, corpus)).isEmpty();

        write(directory.resolve("Child.java"), "class Child {}\n");

        assertThat(CorpusFiles.list(entry, temp, corpus)).extracting(SourceUnit::displayPath)
        .containsExactly("Fake.java/Child.java");
    }

    @Test
    void validatesTheStyleOfACorpusBeforeItIsRead() {
        assertThat(IndentUnit.parse("tab")).hasToString("tab");
        assertThat(IndentUnit.parse("6")).hasToString("6");
        assertThatThrownBy(() -> IndentUnit.parse("wide")).hasMessageContaining("number of spaces: wide");
        assertThatThrownBy(() -> new IndentUnit(true, 2)).hasMessageContaining("Invalid indentation unit");
        assertThatThrownBy(() -> IndentUnit.ofSpaces(0)).hasMessageContaining("Invalid indentation unit");
        assertThatThrownBy(() -> IndentUnit.ofSpaces(9)).hasMessageContaining("Invalid indentation unit");
        assertThatThrownBy(() -> new Style(IndentUnit.ofTab(), 3)).hasMessageContaining("Continuation indentation");
        assertThatThrownBy(() -> new Style(IndentUnit.ofTab(), -1)).hasMessageContaining("Continuation indentation");
    }

    private static void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
