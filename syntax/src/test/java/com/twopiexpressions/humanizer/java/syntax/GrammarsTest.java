// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static com.twopiexpressions.humanizer.java.syntax.Models.read;
import static com.twopiexpressions.humanizer.java.syntax.Models.repoRoot;
import static com.twopiexpressions.humanizer.java.syntax.Models.token;
import static com.twopiexpressions.humanizer.java.syntax.Models.tokens;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreeScanner;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GrammarsTest {

    @Test
    void distinguishesWrittenConstructorsFromCompactRecordConstructors() throws IOException {
        Path fixture = repoRoot().resolve("samples/input/source-grammar-branch-witnesses/ConstructorShapes.java");
        SourceModel model = read(Files.readAllBytes(fixture), fixture.getFileName().toString());
        List<MethodTree> methods = new ArrayList<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitMethod(MethodTree method, Void unused) {
                methods.add(method);
                return super.visitMethod(method, unused);
            }
        }.scan(model.unit(), null);

        assertThat(methods).extracting(
            method -> method.getName().toString(),
            method -> Grammars.isCompactConstructor(model.element(method))
        )
        .containsExactly(
            tuple("<init>", false),
            tuple("<init>", true),
            tuple("measure", false),
            tuple("<init>", false),
            tuple("<init>", false)
        );

        assertThat(token(model, "new").owner().kind()).isEqualTo(Tree.Kind.NEW_CLASS);
    }

    @Test
    void keepsAnnotationsOnTheRecordComponentThatOwnsThem() throws IOException {
        Path fixture = repoRoot().resolve("samples/input/documentation-lexical-boundaries/Bundle.java");
        byte[] bytes = Files.readAllBytes(fixture);
        SourceModel model = read(bytes, fixture.getFileName().toString());
        ClassTree record = (ClassTree) model.unit().getTypeDecls().getFirst();
        VariableTree component = (VariableTree) record.getMembers().getFirst();
        MethodTree constructor = (
            record.getMembers().stream().filter(MethodTree.class::isInstance)
            .map(MethodTree.class::cast).findFirst().orElseThrow()
        );
        var annotation = component.getModifiers().getAnnotations().getFirst();

        assertThat(model.bytes()).isEqualTo(bytes);
        assertThat(model.element(annotation).parent()).isSameAs(model.element(component.getModifiers()));
        assertThat(constructor.getParameters()).extracting(model::element).containsOnlyNulls();
    }

    @Test
    void usesJavacIdentifierNamesWithoutDroppingTheOriginalSpelling() throws IOException {
        Path fixture = repoRoot().resolve("samples/input/ignorable-identifier-characters/InvisibleSpelling.java");
        byte[] bytes = Files.readAllBytes(fixture);
        SourceModel model = read(bytes, fixture.getFileName().toString());

        assertThat(model.bytes()).isEqualTo(bytes);

        assertThat(tokens(model, "value")).extracting(Token::text)
        .containsExactly("va\\u200Clue", "v\\u0000a\\u200Clue");

        String supplementary = "l" + Character.toString(0xE0001) + "ength";
        assertThat(token(model, supplementary).text()).isEqualTo("l\\uDB40\\uDC01ength");
        assertThat(token(model, "class").role()).isEqualTo(Role.KEYWORD);
        assertThat(token(model, "record").role()).isEqualTo(Role.KEYWORD);
        assertThat(token(model, "non-sealed").text()).isEqualTo("no\\u0000n-sea\\u0000led");
    }

    @Test
    void optionalAccessorsReportAbsenceOnOrdinaryParsedTrees() {
        SourceModel model = read("class T { int result(int value) { return switch (value) { default -> 0; }; } }");
        Tree ordinaryCase = token(model, "->").owner().tree();
        Tree literal = token(model, "0").owner().tree();

        assertThat(ordinaryCase.getKind()).isEqualTo(Tree.Kind.CASE);
        assertThat(Grammars.reflectTree(ordinaryCase, "getGuard")).isNull();

        assertThat(Grammars.reflectList(ordinaryCase, "getLabels")).extracting(Tree::getKind)
        .containsExactly(Tree.Kind.DEFAULT_CASE_LABEL);

        assertThat(Grammars.reflectList(literal, "getNestedPatterns")).isEmpty();
    }

    @Test
    void givesQualifiedModuleDirectivesTheirKeywordsAndSeparators() throws IOException {
        Path fixture = repoRoot().resolve("samples/input/qualified-module-directives/module-info.java");
        byte[] bytes = Files.readAllBytes(fixture);
        SourceModel model = read(bytes, fixture.getFileName().toString());

        assertThat(model.bytes()).isEqualTo(bytes);
        assertThat(tokens(model, "to")).extracting(Token::role, token -> token.owner().kind()).containsExactly(
            tuple(Role.KEYWORD, Tree.Kind.EXPORTS), tuple(Role.KEYWORD, Tree.Kind.OPENS)
        );
        assertThat(tokens(model, ",")).extracting(Token::role, token -> token.owner().kind()).containsExactly(
            tuple(Role.SEPARATOR, Tree.Kind.EXPORTS),
            tuple(Role.SEPARATOR, Tree.Kind.OPENS),
            tuple(Role.SEPARATOR, Tree.Kind.PROVIDES)
        );
        assertThat(token(model, "with").owner().kind()).isEqualTo(Tree.Kind.PROVIDES);
    }

    @Test
    void givesExplicitTypeArgumentBracketsToTheirMemberReference() throws IOException {
        Path fixture = repoRoot().resolve("samples/input/annotated-dimension-ownership/ExplicitMemberReferences.java");
        byte[] bytes = Files.readAllBytes(fixture);
        SourceModel model = read(bytes, fixture.getFileName().toString());

        assertThat(model.bytes()).isEqualTo(bytes);

        assertThat(tokens(model, "<")).filteredOn(part -> part.owner().kind() == Tree.Kind.MEMBER_REFERENCE)
        .extracting(Token::role).containsExactly(Role.OPEN, Role.OPEN);

        assertThat(tokens(model, "new")).extracting(Token::role, token -> token.owner().kind()).containsExactly(
            tuple(Role.NAME, Tree.Kind.MEMBER_REFERENCE), tuple(Role.NAME, Tree.Kind.MEMBER_REFERENCE)
        );
    }

    @Test
    void keepsPositionsAndRolesAcrossRecordConstructorsEnumBodiesAndArrayDimensions() throws IOException {
        Path fixture = repoRoot().resolve("samples/input/structured-source-boundaries/StructuredForms.java");
        byte[] bytes = Files.readAllBytes(fixture);
        SourceModel model = read(bytes, fixture.getFileName().toString());

        assertThat(model.bytes()).isEqualTo(bytes);
        assertThat(tokens(model, "Compact")).extracting(Token::role, token -> token.owner().kind()).containsExactly(
            tuple(Role.NAME, Tree.Kind.RECORD), tuple(Role.NAME, Tree.Kind.METHOD)
        );
        assertThat(tokens(model, "Explicit")).extracting(Token::role, token -> token.owner().kind()).containsExactly(
            tuple(Role.NAME, Tree.Kind.RECORD), tuple(Role.NAME, Tree.Kind.METHOD), tuple(Role.NAME, Tree.Kind.METHOD)
        );
        assertThat(List.of(token(model, "PAUSED"), token(model, "shared"), token(model, "stacked")))
        .extracting(Token::role, token -> token.owner().kind()).containsOnly(tuple(Role.NAME, Tree.Kind.VARIABLE));
    }

    @Test
    void preservesUnnamedRecordPatternsWithMixedChildrenAndTrivia() throws IOException {
        Path fixture = repoRoot().resolve("samples/input/structured-source-boundaries/PatternCondition.java");
        byte[] bytes = Files.readAllBytes(fixture);
        SourceModel model = read(bytes, fixture.getFileName().toString());
        List<Token> unnamed = tokens(model, "_");

        assertThat(model.bytes()).isEqualTo(bytes);
        assertThat(unnamed).extracting(Token::text).containsExactly("_", "_", "_", "_", "\\u005f");
        assertThat(unnamed).allSatisfy(token -> {
            assertThat(token.role()).isEqualTo(Role.KEYWORD);
            assertThat(token.owner().kind().name()).isIn("DECONSTRUCTION_PATTERN", "ANY_PATTERN");
        });
    }

    @Test
    void givesAClassItsKeywordNameAndBrackets() {
        SourceModel model = read("class T<X> extends B implements C, D {\n}\n");

        assertThat(List.of(
            token(model, "class"),
            token(model, "T"),
            token(model, "<"),
            token(model, ">"),
            token(model, "extends"),
            token(model, "implements"),
            token(model, ","),
            token(model, "{"),
            token(model, "}")
        ))
        .extracting(Token::role, token -> token.owner().kind())
        .containsExactly(
            tuple(Role.KEYWORD, Tree.Kind.CLASS),
            tuple(Role.NAME, Tree.Kind.CLASS),
            tuple(Role.OPEN, Tree.Kind.CLASS),
            tuple(Role.CLOSE, Tree.Kind.CLASS),
            tuple(Role.KEYWORD, Tree.Kind.CLASS),
            tuple(Role.KEYWORD, Tree.Kind.CLASS),
            tuple(Role.SEPARATOR, Tree.Kind.CLASS),
            tuple(Role.OPEN, Tree.Kind.CLASS),
            tuple(Role.CLOSE, Tree.Kind.CLASS)
        );
    }

    @Test
    void givesAMethodItsNameParenthesesAndThrows() {
        SourceModel model = read("class T {\n    void m(int a, int b) throws E {\n    }\n}\n");

        assertThat(
            List.of(token(model, "m"), token(model, "("), token(model, ","), token(model, ")"), token(model, "throws"))
        )
        .extracting(Token::role, token -> token.owner().kind())
        .containsExactly(
            tuple(Role.NAME, Tree.Kind.METHOD),
            tuple(Role.OPEN, Tree.Kind.METHOD),
            tuple(Role.SEPARATOR, Tree.Kind.METHOD),
            tuple(Role.CLOSE, Tree.Kind.METHOD),
            tuple(Role.KEYWORD, Tree.Kind.METHOD)
        );
    }

    @Test
    void givesAnIfItsKeywords() {
        SourceModel model = read("class T {\n    void m(boolean a) {\n        if (a) x(); else y();\n    }\n}\n");

        assertThat(List.of(token(model, "if"), token(model, "else")))
        .extracting(Token::role, token -> token.owner().kind())
        .containsOnly(tuple(Role.KEYWORD, Tree.Kind.IF));
    }

    @Test
    void givesAVariableItsNameAndOperator() {
        SourceModel model = read("class T {\n    int x = 1 + 2;\n}\n");

        assertThat(List.of(token(model, "x"), token(model, "="), token(model, "+"), token(model, ";")))
        .extracting(Token::role, token -> token.owner().kind())
        .containsExactly(
            tuple(Role.NAME, Tree.Kind.VARIABLE),
            tuple(Role.OPERATOR, Tree.Kind.VARIABLE),
            tuple(Role.OPERATOR, Tree.Kind.PLUS),
            tuple(Role.TERMINATOR, Tree.Kind.VARIABLE)
        );
    }

    @Test
    void givesTheNameBeforeBracketsToItsVariable() {
        SourceModel model = read("class T {\n    int b[];\n}\n");

        assertThat(token(model, "b")).extracting(Token::role, token -> token.owner().kind())
        .containsExactly(Role.NAME, Tree.Kind.VARIABLE);

        assertThat(token(model, "[").owner().kind()).isEqualTo(Tree.Kind.ARRAY_TYPE);
    }

    @Test
    void givesExplicitTypeArgumentBracketsToTheInvocation() {
        SourceModel model = read(
            "class T {\n    Object m() {\n        return java.util.List.<String>of();\n    }\n}\n"
        );

        assertThat(token(model, "<").owner().kind()).isEqualTo(Tree.Kind.METHOD_INVOCATION);

        assertThat(token(model, "of")).extracting(Token::role, token -> token.owner().kind())
        .containsExactly(Role.NAME, Tree.Kind.MEMBER_SELECT);
    }

    @Test
    void givesTheSemicolonAfterAnExistingResourceToTheTry() {
        SourceModel model = read(
            "class T {\n    void m(AutoCloseable a) throws Exception {\n        try (a) {\n        }\n"
            + "        try (a; a) {\n        }\n    }\n}\n"
        );

        assertThat(tokens(model, ";")).extracting(token -> token.owner().kind()).containsExactly(Tree.Kind.TRY);
    }

    @Test
    void givesEveryEnumConstantItsName() {
        SourceModel model = read(
            "enum E {\n    A, B(), C(1), D {\n    }, F(2) {\n    };\n    E() {\n    }\n    E(int x) {\n    }\n}\n"
        );

        for (String name : List.of("A", "B", "C", "D", "F")) {
            assertThat(token(model, name)).extracting(Token::role, token -> token.owner().kind())
            .containsExactly(Role.NAME, Tree.Kind.VARIABLE);
        }
    }

    @Test
    void ownsTriviaByTheElementWhoseGapHoldsThem() {
        SourceModel model = read("class T {\n    // note\n    int x;\n}\n");
        Token comment = model.tokens().stream().filter(
            token -> token.kind() == TokenKind.LINE_COMMENT
        ).findFirst().orElseThrow();

        assertThat(comment.owner().kind()).isEqualTo(Tree.Kind.CLASS);
        assertThat(comment.role()).isNull();
    }
}
