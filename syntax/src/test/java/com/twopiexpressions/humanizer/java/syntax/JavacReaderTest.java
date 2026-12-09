// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class JavacReaderTest {

    @Test
    void parsesCurrentSyntaxWithoutALevel() {
        String text = (
            "record P(int x) {}\n" +
            "class T {\n" +
            "    boolean m(Object o) {\n" +
            "        return o instanceof P(var x) && x > 0;\n" +
            "    }\n" +
            "}\n"
        );
        JavacReader.Parsed parsed = JavacReader.parse(text, "T.java", OptionalInt.empty());

        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.level()).isEqualTo(Runtime.version().feature());
        assertThat(parsed.unit().getTypeDecls()).hasSize(2);
    }

    @Test
    void retriesAtLevel8WhenNoLevelIsGiven() {
        JavacReader.Parsed parsed = JavacReader.parse("class T {\n    int _ = 1;\n}\n", "T.java", OptionalInt.empty());

        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.level()).isEqualTo(8);
    }

    @Test
    void neverRetriesAGivenLevel() {
        JavacReader.Parsed parsed = JavacReader.parse("class T {\n    int _ = 1;\n}\n", "T.java", OptionalInt.of(25));

        assertThat(parsed.errors()).isNotEmpty();
        assertThat(parsed.level()).isEqualTo(25);
    }

    @Test
    void parsesAModuleDeclarationAtLevel9AtLeast() {
        JavacReader.Parsed parsed = JavacReader.parse(
            "module m {\n    requires java.base;\n}\n", "module-info.java", OptionalInt.of(8)
        );

        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.level()).isEqualTo(9);
    }

    @Test
    void reportsASyntaxErrorWithItsLine() {
        JavacReader.Parsed parsed = JavacReader.parse("class T {\n    int x = ;\n}\n", "T.java", OptionalInt.empty());

        assertThat(parsed.errors()).isNotEmpty();
        assertThat(parsed.errors().get(0).line()).isEqualTo(2);
    }

    @Test
    void preservesTheSourceNameWhenItsUriNeedsEscaping() {
        String fileName = "A source #1 (100%).java";
        JavacReader.Parsed parsed = JavacReader.parse("class T {}", fileName, OptionalInt.empty());

        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.unit().getSourceFile().toUri().getPath()).isEqualTo("/" + fileName);
    }

    @Test
    void reportsAnUnsupportedSourceLevelWithoutASourceExcerpt() {
        int unsupported = JavacReader.OLDEST_LEVEL - 1;
        Outcome outcome = Syntax.read(
            "class T {}".getBytes(StandardCharsets.UTF_8),
            ReadOptions.of("T.java").withSourceLevel(unsupported)
        );

        assertThat(outcome).isInstanceOfSatisfying(
            Outcome.Declined.class,
            declined -> {
                assertThat(declined.diagnostic().line()).isEqualTo(1);
                assertThat(declined.diagnostic().column()).isEqualTo(1);
                assertThat(declined.diagnostic().sourceLine()).isNull();
                assertThat(declined.diagnostic().message()).contains("Source option", "no longer supported");
            }
        );
    }
}
