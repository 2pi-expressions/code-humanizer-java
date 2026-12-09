// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class JavacTest {

    @Test
    void parsesModernSyntaxAtItsLevel() {
        ParsedSource parsed = Javac.parse("record R(int a) {}", 25, "R.java");

        assertThat(parsed.parsed()).isTrue();
        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.unit()).isNotNull();
    }

    @Test
    void reportsSyntaxBeyondTheLevel() {
        ParsedSource parsed = Javac.parse("record R(int a) {}", 8, "R.java");

        assertThat(parsed.parsed()).isFalse();
        assertThat(parsed.errors().getFirst()).startsWith("1:");
    }

    @Test
    void reportsSyntaxErrors() {
        ParsedSource recovered = Javac.parse("class A {", 25, "A.java");

        assertThat(recovered.unit()).isNotNull();
        assertThat(recovered.errors()).isNotEmpty();
        assertThat(recovered.parsed()).isFalse();
        assertThat(new ParsedSource("class A {", null, null, List.of()).parsed()).isFalse();
    }

    @Test
    void keepsWarningsOutOfTheErrors() {
        ParsedSource parsed = Javac.parse("class T { int _ = 1; }", 8, "T.java");

        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.parsed()).isTrue();
    }

    @Test
    void reportsASourceNameThatCannotFormAUriAsAFailedParse() {
        ParsedSource parsed = Javac.parse("class T {}", 25, "T[1].java");

        assertThat(parsed.parsed()).isFalse();
        assertThat(parsed.unit()).isNull();
        assertThat(parsed.errors()).singleElement().satisfies(
            error -> assertThat(error).startsWith("0:0 javac failed: java.lang.IllegalArgumentException")
        );
        assertThat(Javac.parse("class T {}", 25, "With Space.java").parsed()).isTrue();
    }

    @Test
    void parsesModuleDeclarations() {
        assertThat(Javac.parse("module m { requires java.base; }", 9, "module-info.java").parsed()).isTrue();
    }

    @Test
    void reportsPositionsAsOffsetsIntoTheText() {
        String text = "class A { int x = 0x10; }";
        ParsedSource parsed = Javac.parse(text, 25, "A.java");
        var field = (com.sun.source.tree.VariableTree) (
            (com.sun.source.tree.ClassTree) parsed.unit().getTypeDecls().getFirst()
        ).getMembers().getFirst();

        assertThat(
            text.substring((int) parsed.start(field.getInitializer()), (int) parsed.end(field.getInitializer()))
        ).isEqualTo(
            "0x10"
        );
    }
}
