// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.sun.source.tree.Tree;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class SpansTest {

    @Test
    void nestsSpansByContainment() {
        Spans.Built built = build("class T {\n    int x = 1;\n}\n");

        assertThat(outline(built.root())).isEqualTo(
            "COMPILATION_UNIT(CLASS(VARIABLE(PRIMITIVE_TYPE INT_LITERAL)))"
        );
    }

    @Test
    void nestsAnEnumConstantsBodyInsideItsVariable() {
        Spans.Built built = build("enum E {\n    A(1) {\n    };\n}\n");

        assertThat(outline(built.root())).isEqualTo(
            "COMPILATION_UNIT(ENUM(VARIABLE(ENUM(NEW_CLASS(INT_LITERAL)))))"
        );
    }

    @Test
    void separatesTheMinusThatJavacFoldsIntoALiteral() {
        Spans.Built built = build("class T {\n    int x = - /* c */ 1;\n}\n");

        assertThat(built.tokens()).filteredOn(token -> token.owner().kind() == Tree.Kind.INT_LITERAL)
        .extracting(Token::kind, Token::text)
        .containsExactly(
            tuple(TokenKind.OPERATOR, "-"),
            tuple(TokenKind.WHITESPACE, " "),
            tuple(TokenKind.BLOCK_COMMENT, "/* c */"),
            tuple(TokenKind.WHITESPACE, " "),
            tuple(TokenKind.LITERAL, "1")
        );
    }

    @Test
    void keepsEscapedSignsDigitsTriviaAndSuffixesInTheirOwnTokens() throws IOException {
        Path fixture = Models.repoRoot().resolve("samples/input/escaped-signed-literals/EscapedSignedLiterals.java");
        byte[] bytes = Files.readAllBytes(fixture);
        SourceModel model = Models.read(bytes, fixture.getFileName().toString());

        assertThat(model.bytes()).isEqualTo(bytes);

        assertThat(model.tokens()).filteredOn(token -> token.kind() == TokenKind.BLOCK_COMMENT)
        .extracting(Token::value).containsExactly("/* sign */", "/* first digit */", "/* separator */");

        assertThat(model.tokens()).filteredOn(token -> token.role() == Role.OPERATOR && token.text().equals("\\u002d"))
        .singleElement().satisfies(sign -> {
            assertThat(sign.value()).isEqualTo("-");
            assertThat(model.text().substring(sign.start(), sign.end())).isEqualTo("\\u002d");
        });

        assertThat(model.tokens()).filteredOn(token -> token.kind() == TokenKind.LITERAL).extracting(Token::text)
        .containsExactly(
            "2_147_483_648", "\\u0032147483648", "2147483648", "9_223_372_036_854_775_808\\u006c", "15l", "0x1_000",
            "1.3e-4", "\\u0022-\\u0022"
        );
    }

    @Test
    void keepsAConcatenationOfStringLiteralsAsItsParts() {
        Spans.Built built = build("class T {\n    String s = \"a\"\n        + /* b */ \"b\";\n}\n");

        assertThat(built.tokens()).filteredOn(token -> !token.isTrivia() && token.start() >= 25)
        .extracting(Token::kind, Token::text)
        .containsExactly(
            tuple(TokenKind.LITERAL, "\"a\""),
            tuple(TokenKind.OPERATOR, "+"),
            tuple(TokenKind.LITERAL, "\"b\""),
            tuple(TokenKind.OPERATOR, ";"),
            tuple(TokenKind.OPERATOR, "}")
        );
    }

    @Test
    void rebuildsEveryFeatureCorpusFile() throws IOException {
        for (Path file : featureFiles()) {
            SourceText source = SourceText.decode(Files.readAllBytes(file), StandardCharsets.UTF_8);
            Spans.Built built = build(source.text());
            String rebuilt = built.tokens().stream().map(Token::text).collect(Collectors.joining());

            assertThat(rebuilt).as(file.toString()).isEqualTo(source.text());
        }
    }

    static List<Path> featureFiles() throws IOException {
        Path root = Path.of(System.getProperty("humanizer.repoRoot")).resolve("conformance/src/corpus/features");
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
    }

    private static Spans.Built build(String text) {
        JavacReader.Parsed parsed = JavacReader.parse(text, "T.java", OptionalInt.empty());
        assertThat(parsed.errors()).isEmpty();
        return Spans.build(text, parsed.unit(), parsed.positions());
    }

    private static String outline(Element element) {
        if (element.children().isEmpty()) {
            return element.kind().name();
        }
        List<String> children = new ArrayList<>();
        for (Element child : element.children()) {
            children.add(outline(child));
        }
        return element.kind() + "(" + String.join(" ", children) + ")";
    }
}
