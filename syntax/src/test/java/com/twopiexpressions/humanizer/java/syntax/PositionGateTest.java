// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.source.tree.Tree;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Gate "stable source ranges". Every element's tokens start and end exactly where javac's span does, and the tokens
 * javac does not position have the lines, columns, and roles the fixtures state.
 */
class PositionGateTest {

    private static final Path FIXTURES = Path.of("src/test/fixtures");

    /**
     * A token javac does not position.
     *
     * @param file the fixture
     * @param value the token's text
     * @param occurrence which occurrence of the text, from 0
     * @param line its 1-based line
     * @param column its 1-based column, in UTF-16 characters, a tab counting as one
     * @param role its role
     * @param owner the kind of its owner
     */
    record Expected(String file, String value, int occurrence, int line, int column, Role role, Tree.Kind owner) {
    }

    private static final List<Expected> EXPECTED = List.of(
        new Expected("positions/Positions.java", "tabs", 0, 4, 7, Role.NAME, Tree.Kind.METHOD),
        new Expected("positions/Positions.java", "(", 0, 4, 11, Role.OPEN, Tree.Kind.METHOD),
        new Expected("positions/Positions.java", "if", 0, 5, 3, Role.KEYWORD, Tree.Kind.IF),
        new Expected("positions/Positions.java", "(", 1, 5, 6, Role.OPEN, Tree.Kind.PARENTHESIZED),
        new Expected("positions/Positions.java", "for", 0, 8, 3, Role.KEYWORD, Tree.Kind.FOR_LOOP),
        new Expected("positions/PositionsCrlf.java", "tabs", 0, 4, 7, Role.NAME, Tree.Kind.METHOD),
        new Expected("positions/PositionsCrlf.java", "if", 0, 5, 3, Role.KEYWORD, Tree.Kind.IF),
        new Expected("positions/PositionsCrlf.java", "for", 0, 8, 3, Role.KEYWORD, Tree.Kind.FOR_LOOP),
        new Expected("positions/PositionsElse.java", "else", 0, 5, 15, Role.KEYWORD, Tree.Kind.IF),
        new Expected("positions/PositionsElse.java", "if", 1, 5, 30, Role.KEYWORD, Tree.Kind.IF),
        new Expected("positions/PositionsElse.java", "return", 0, 6, 13, Role.KEYWORD, Tree.Kind.RETURN),
        new Expected("positions/PositionsElse.java", ")", 2, 5, 39, Role.CLOSE, Tree.Kind.PARENTHESIZED)
    );

    @Test
    void elementsStartAndEndAtTheirTokens() throws IOException {
        List<Path> files = new ArrayList<>(SpansTest.featureFiles());
        try (Stream<Path> walk = Files.walk(FIXTURES)) {
            walk.filter(path -> path.toString().endsWith(".java")).sorted().forEach(files::add);
        }
        for (Path file : files) {
            SourceModel model = Models.read(Files.readAllBytes(file), file.getFileName().toString());
            List<Element> elements = new ArrayList<>();
            collect(model.root(), elements);

            for (Element element : elements) {
                if (element.tree() == model.unit()) {
                    continue;
                }
                Token last = model.lastToken(element.tree());
                assertThat(model.firstToken(element.tree()).start()).as(file + " " + element).isEqualTo(
                    element.start()
                );
                if (element.kind() == Tree.Kind.MODULE) {
                    // A quirk: javac's span of a module declaration runs to the end of the file.
                    assertThat(model.tokens().subList(last.index() + 1, model.tokens().size())).allMatch(
                        Token::isTrivia
                    );
                    assertThat(element.end()).isEqualTo(model.text().length());
                } else {
                    assertThat(last.end()).as(file + " " + element).isEqualTo(element.end());
                }
            }
        }
    }

    @Test
    void tokensJavacDoesNotPositionHaveTheirStatedPlaces() throws IOException {
        for (Expected expected : EXPECTED) {
            Path file = FIXTURES.resolve(expected.file());
            SourceModel model = Models.read(Files.readAllBytes(file), file.getFileName().toString());
            Token token = Models.tokens(model, expected.value()).get(expected.occurrence());

            assertThat(List.of(model.line(token.start()), model.column(token.start()))).as(expected.toString())
            .containsExactly(expected.line(), expected.column());

            assertThat(token.role()).as(expected.toString()).isEqualTo(expected.role());
            assertThat(token.owner().kind()).as(expected.toString()).isEqualTo(expected.owner());
        }
    }

    private static void collect(Element element, List<Element> elements) {
        elements.add(element);
        for (Element child : element.children()) {
            collect(child, elements);
        }
    }
}
