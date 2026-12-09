package com.twopiexpressions.humanizer.java.conformance.corpus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.twopiexpressions.humanizer.java.conformance.TestPaths;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CorpusManifestTest {

    @Test
    void parsesEntriesAndSkipsComments() {
        List<CorpusEntry> entries = CorpusManifest.parse(
            List.of(
                "# comment",
                "",
                "gson core 8 2 2 maven com.google.code.gson:gson:2.15.0  # trailing comment",
                "self extended 25 tab 0 local a/src/main/java b/src/test/java"
            )
        );

        assertThat(entries).containsExactly(
            new CorpusEntry(
                "gson",
                Tier.CORE,
                8,
                new Style(IndentUnit.ofSpaces(2), 2),
                new Origin.Maven("com.google.code.gson:gson:2.15.0")
            ),
            new CorpusEntry(
                "self",
                Tier.EXTENDED,
                25,
                new Style(IndentUnit.ofTab(), 0),
                new Origin.Local(List.of("a/src/main/java", "b/src/test/java"))
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "x huge 8 4 0 maven g:a:1",
            "x core 7 4 0 maven g:a:1",
            "x core 26 4 0 maven g:a:1",
            "x core 8 0 0 maven g:a:1",
            "x core 8 four 0 maven g:a:1",
            "x core 8 4 3 maven g:a:1",
            "x core 8 4 0 ftp g:a:1",
            "x core 8 4 0 maven g:a:1 g:b:1",
            "x core 8 4 0",
        }
    )
    void rejectsInvalidLines(String line) {
        assertThatThrownBy(() -> CorpusManifest.parse(List.of(line)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("Corpus manifest line 1: ");
    }

    @Test
    void rejectsDuplicateIds() {
        assertThatThrownBy(
            () -> CorpusManifest.parse(List.of("x core 8 4 0 maven g:a:1", "x core 8 4 0 maven g:b:1"))
        )
        .hasMessage("Corpus manifest line 2: Duplicate entry id x");
    }

    @Test
    void keepsSmallProjectsAndGeneratedInputsInTheirOwnTier() throws IOException {
        List<CorpusEntry> entries = CorpusManifest.read(TestPaths.repoRoot().resolve("conformance/corpus.txt"));

        assertThat(entries).filteredOn(entry -> entry.tier() == Tier.CORE)
        .extracting(CorpusEntry::id).contains("humanizer-self", "java-features");

        assertThat(entries).filteredOn(entry -> entry.tier() == Tier.EXTENDED).isNotEmpty();

        assertThat(entries).filteredOn(entry -> entry.tier() == Tier.SMALL && entry.origin() instanceof Origin.Maven)
        .extracting(CorpusEntry::id).contains("minimal-json", "nanojson");

        assertThat(entries).filteredOn(entry -> entry.tier() == Tier.SMALL && entry.origin() instanceof Origin.Local)
        .extracting(CorpusEntry::id).contains("nanojson-stripped", "minimal-json-obfuscated");
    }
}
