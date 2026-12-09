// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.source.tree.BindingPatternTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/**
 * The self-checks on inconsistent input. javac cannot be made to produce it from source, so the tests give it through
 * the package-private methods that hold the checks.
 */
class SelfCheckTest {

    @Test
    void rejectsInstanceInitializerFormsOutsideSupportedBraceOwners() {
        ReadOptions options = ReadOptions.of("Initializer.java").withSourceLevel(25);
        Map<String, String> rejected = Map.of(
            "{ }\nvoid main() { }",
                "class, interface, annotation type, enum, record, method or field expected",
            "record Initializer() { { } }",
                "instance initializers not allowed in records",
            "interface Initializer { { } }",
                "initializers not allowed in interfaces",
            "@interface Initializer { { } }",
                "initializers not allowed in interfaces"
        );
        for (var sample : rejected.entrySet()) {
            Outcome outcome = Syntax.read(sample.getKey().getBytes(StandardCharsets.UTF_8), options);
            assertThat(outcome).as(sample.getKey()).isInstanceOfSatisfying(
                Outcome.Declined.class, declined -> assertThat(declined.reason()).contains(sample.getValue())
            );
        }
    }

    @Test
    void rejectsAMissingPositionForANamedRecordPatternComponent() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples/input");
        Path fixture = samples.resolve("structured-source-boundaries/PatternCondition.java");
        String text = Files.readString(fixture);
        JavacReader.Parsed parsed = JavacReader.parse(text, fixture.getFileName().toString(), OptionalInt.empty());
        List<Tree> namedPatterns = new ArrayList<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitBindingPattern(BindingPatternTree pattern, Void unused) {
                if (pattern.getVariable().getName().contentEquals("end")) {
                    namedPatterns.add(pattern);
                }
                return super.visitBindingPattern(pattern, unused);
            }
        }.scan(parsed.unit(), null);

        assertThat(parsed.errors()).isEmpty();
        assertThat(namedPatterns).hasSize(1);
        Tree binding = namedPatterns.getFirst();
        SourcePositions positions = withoutPositions(parsed, tree -> tree == binding);
        Spans.Built built = Spans.build(text, parsed.unit(), positions);

        assertThat(built.elements()).doesNotContainKey(binding);

        assertThatThrownBy(() -> GapParser.parse(built, new TreeMap<>()))
        .isInstanceOfSatisfying(
            LayerDefect.class,
            defect -> {
                assertThat(defect.check()).isEqualTo("gap grammar");
                assertThat(defect.offset()).isEqualTo(text.indexOf("Segment(Level(_)"));
                assertThat(defect.getMessage()).isEqualTo(
                    "DECONSTRUCTION_PATTERN [IDENTIFIER '(' DECONSTRUCTION_PATTERN ',' VARIABLE ')']"
                );
            }
        );
    }

    @Test
    void rejectsDetachedConstructorAndAnnotationMemberSpans() {
        rejectsMissingSpans(
            "class Sample { Sample() { } }",
            "Sample()",
            "METHOD",
            new OmittedSpan(Tree.Kind.CLASS, "class Sample")
        );
        rejectsMissingSpans(
            "@interface Sample { public String key(); }",
            "@interface",
            "ANNOTATION_TYPE",
            new OmittedSpan(Tree.Kind.METHOD, "public String key")
        );
    }

    @Test
    void rejectsAnonymousClassSpansAttachedToTheWrongInitializer() {
        rejectsMissingSpans(
            "class Sample { Object value = true ? new Object() { } : null; }",
            "Object value",
            "VARIABLE",
            new OmittedSpan(Tree.Kind.CONDITIONAL_EXPRESSION, "true ?"),
            new OmittedSpan(Tree.Kind.NEW_CLASS, "new Object")
        );
        rejectsMissingSpans(
            "class Sample { Object value = new Parent(new Object() { }); } class Parent { Parent(Object arg) { } }",
            "Object value",
            "VARIABLE",
            new OmittedSpan(Tree.Kind.NEW_CLASS, "new Parent"),
            new OmittedSpan(Tree.Kind.NEW_CLASS, "new Object")
        );
    }

    @Test
    void rejectsDisplacedArraySpansInsteadOfBorrowingAnUnrelatedDeclarationName() {
        rejectsMissingSpans(
            "class Sample { void accept(int item[]) { } }",
            "int item",
            "ARRAY_TYPE",
            new OmittedSpan(Tree.Kind.VARIABLE, "int item")
        );
        rejectsMissingSpans(
            "class Sample { void use() { var value = new int[1][]; } }",
            "int[1]",
            "ARRAY_TYPE",
            new OmittedSpan(Tree.Kind.NEW_ARRAY, "new int")
        );
        rejectsMissingSpans(
            "class Sample { int[][] value = new int[1][]; }",
            "int[1]",
            "ARRAY_TYPE",
            new OmittedSpan(Tree.Kind.NEW_ARRAY, "new int")
        );
    }

    @Test
    void rejectsNewClassSpansThatLoseTheirWrittenOwner() {
        rejectsMissingSpans(
            "class Sample { Object value = new Object(); }",
            "class Sample",
            "COMPILATION_UNIT",
            new OmittedSpan(Tree.Kind.VARIABLE, "Object value"),
            new OmittedSpan(Tree.Kind.CLASS, "class Sample")
        );
        rejectsMissingSpans(
            """
            class Sample {
                Object value = new Object() {
                    enum Kind {
                        MEMBER(new Object());
                        Kind(Object value) { }
                    }
                };
            }
            """,
            "enum Kind",
            "ENUM",
            new OmittedSpan(Tree.Kind.NEW_CLASS, "new Object() {"),
            new OmittedSpan(Tree.Kind.CLASS, "{\n        enum Kind"),
            new OmittedSpan(Tree.Kind.VARIABLE, "MEMBER("),
            new OmittedSpan(Tree.Kind.NEW_CLASS, "(new Object())")
        );
        rejectsMissingSpans(
            """
            enum Sample {
                FIRST {
                    enum Kind {
                        MEMBER(new Object());
                        Kind(Object value) { }
                    }
                };
            }
            """,
            "enum Kind",
            "ENUM",
            new OmittedSpan(Tree.Kind.NEW_CLASS, "{\n        enum Kind"),
            new OmittedSpan(Tree.Kind.ENUM, "FIRST {"),
            new OmittedSpan(Tree.Kind.VARIABLE, "MEMBER("),
            new OmittedSpan(Tree.Kind.NEW_CLASS, "(new Object())")
        );
    }

    private record OmittedSpan(Tree.Kind kind, String sourcePrefix) { }

    private static void rejectsMissingSpans(
        String text, String anchor, String rejectedKind, OmittedSpan... omitted
    ) {
        ReadOptions options = ReadOptions.of("Sample.java").withSourceLevel(25);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        assertThat(Syntax.read(bytes, options)).isInstanceOf(Outcome.Read.class);
        JavacReader.Parsed parsed = JavacReader.parse(text, "Sample.java", OptionalInt.of(25));
        List<OmittedSpan> found = new ArrayList<>();
        SourcePositions positions = withoutPositions(
            parsed,
            tree -> {
                long start = parsed.positions().getStartPosition(parsed.unit(), tree);
                for (OmittedSpan span : omitted) {
                    if (
                        tree.getKind() == span.kind() && start >= 0 && text.startsWith(span.sourcePrefix(), (int) start)
                    ) {
                        found.add(span);
                        return true;
                    }
                }
                return false;
            }
        );
        var altered = new JavacReader.Parsed(parsed.unit(), positions, parsed.docs(), parsed.level(), parsed.errors());
        Outcome outcome = Syntax.buildModel(new SourceText(text, false, StandardCharsets.UTF_8), options, altered);
        int offset = text.indexOf(anchor);
        assertThat(offset).isNotNegative();
        Outcome.Diagnostic position = Syntax.diagnostic(text, offset, "");

        assertThat(found).contains(omitted);
        assertThat(outcome).as(text).isInstanceOfSatisfying(
            Outcome.Declined.class,
            declined -> {
                assertThat(declined.reason()).startsWith("layer defect: gap grammar at line " + position.line());
                assertThat(declined.diagnostic().message()).startsWith("layer defect: gap grammar: " + rejectedKind + (
                    " ["
                ));
                assertThat(declined.diagnostic().line()).isEqualTo(position.line());
                assertThat(declined.diagnostic().column()).isEqualTo(position.column());
                assertThat(declined.diagnostic().sourceLine()).isEqualTo(position.sourceLine());
            }
        );
    }

    private static SourcePositions withoutPositions(JavacReader.Parsed parsed, Predicate<Tree> omit) {
        return new SourcePositions() {
            @Override
            public long getStartPosition(CompilationUnitTree unit, Tree tree) {
                return omit.test(tree) ? -1 : parsed.positions().getStartPosition(unit, tree);
            }

            @Override
            public long getEndPosition(CompilationUnitTree unit, Tree tree) {
                return parsed.positions().getEndPosition(unit, tree);
            }
        };
    }

    @Test
    void keepsPositionedChildrenWhenAReportedSpanExtendsPastTheInput() {
        String prefix = "class T { int kept;";
        JavacReader.Parsed parsed = JavacReader.parse(prefix + " void after() {} }", "T.java", OptionalInt.empty());
        ClassTree type = (ClassTree) parsed.unit().getTypeDecls().getFirst();
        Tree field = type.getMembers().getFirst();

        Spans.Built built = Spans.build(prefix, parsed.unit(), parsed.positions());

        assertThat(parsed.errors()).isEmpty();
        assertThat(built.elements()).doesNotContainKey(type).containsKey(field);
        assertThat(built.elements().get(field).parent()).isSameAs(built.root());
        assertThat(built.tokens()).extracting(Token::text).containsExactly(
            "class", " ", "T", " ", "{", " ", "int", " ", "kept", ";"
        );
        SourceText source = new SourceText(prefix, false, StandardCharsets.UTF_8);
        Outcome result = Syntax.buildModel(source, ReadOptions.of("T.java"), parsed);
        assertThat(result).isInstanceOfSatisfying(
            Outcome.Declined.class,
            declined -> {
                assertThat(declined.reason()).startsWith("layer defect: gap grammar at line 1: COMPILATION_UNIT");
                assertThat(declined.diagnostic().line()).isEqualTo(1);
                assertThat(declined.diagnostic().column()).isEqualTo(1);
                assertThat(declined.diagnostic().sourceLine()).isEqualTo(prefix);
            }
        );
    }

    @Test
    void reportsArrayTypeMetadataThatDisagreesWithTheDeclaration() {
        String declaration = "class T { int [ ] values; }";
        JavacReader.Parsed parsed = JavacReader.parse(declaration, "T.java", OptionalInt.empty());
        String disagreeing = declaration.replace("[ ]", "[x]");

        Outcome result = Syntax.buildModel(
            new SourceText(disagreeing, false, StandardCharsets.UTF_8), ReadOptions.of("T.java"), parsed
        );

        assertThat(result).isInstanceOfSatisfying(
            Outcome.Declined.class,
            declined -> {
                assertThat(declined.reason()).startsWith("layer defect: gap grammar at line 1: ARRAY_TYPE");
                assertThat(declined.diagnostic().column()).isEqualTo(declaration.indexOf("int") + 1);
                assertThat(declined.diagnostic().sourceLine()).isEqualTo(disagreeing);
            }
        );
    }

    @Test
    void declinesSpansThatOverlapWithoutNesting() {
        List<? extends Tree> trees = trees();
        Element root = new Element(trees.get(0), 0, 20, -1);
        List<Element> spans = List.of(new Element(trees.get(1), 0, 10, 0), new Element(trees.get(2), 5, 15, 1));

        assertThatThrownBy(() -> Spans.nest(root, spans)).isInstanceOf(LayerDefect.class).hasMessageContaining(
            "overlaps"
        )
        .extracting(defect -> ((LayerDefect) defect).check()).isEqualTo("spans nest");
    }

    @Test
    void declinesTokensThatLeaveAHoleOverlapOrEndEarly() {
        assertThatThrownBy(() -> Spans.checkCoverage(List.of(token(0, 2), token(3, 5)), 5)).isInstanceOf(
            LayerDefect.class
        );
        assertThatThrownBy(() -> Spans.checkCoverage(List.of(token(0, 3), token(2, 5)), 5)).isInstanceOf(
            LayerDefect.class
        );

        assertThatThrownBy(() -> Spans.checkCoverage(List.of(token(0, 3)), 5)).isInstanceOf(LayerDefect.class)
        .hasMessage("the tokens end before the text does");
    }

    @Test
    void declinesAGapThatMatchesNoGrammar() {
        String text = "class T {\n    void m(boolean a) {\n        if (a) x();\n    }\n}\n";
        JavacReader.Parsed parsed = JavacReader.parse(text, "T.java", OptionalInt.empty());
        Spans.Built built = Spans.build(text, parsed.unit(), parsed.positions());
        Element statement = built.elements().values().stream().filter(
            element -> element.kind() == Tree.Kind.IF
        ).findFirst().orElseThrow();
        Token keyword = statement.gapTokens().stream().filter(
            token -> token.value().equals("if")
        ).findFirst().orElseThrow();
        statement.gapTokens().add(
            statement.gapTokens().indexOf(keyword) + 1,
            new Token(TokenKind.KEYWORD, keyword.end(), keyword.end(), "", "else")
        );

        assertThatThrownBy(() -> GapParser.parse(built, new TreeMap<>())).isInstanceOf(LayerDefect.class)
        .hasMessageStartingWith("IF ['if' 'else'")
        .extracting(defect -> ((LayerDefect) defect).check()).isEqualTo("gap grammar");
    }

    @Test
    void refusesJavacRecoveryTreesThatHaveNoGrammar() {
        String text = "class T { int value = ; }";
        var parsed = Javac.parse(text, 25, "T.java");
        ClassTree type = (ClassTree) parsed.unit().getTypeDecls().get(0);
        Tree expression = ((VariableTree) type.getMembers().get(0)).getInitializer();
        int offset = Math.toIntExact(parsed.start(expression));
        Element recovered = new Element(expression, offset, offset, 0);
        Spans.Built model = new Spans.Built(recovered, Map.of(expression, recovered), List.of());

        assertThat(parsed.errors()).isNotEmpty();
        assertThatThrownBy(() -> GapParser.parse(model, new TreeMap<>())).isInstanceOfSatisfying(
            LayerDefect.class,
            defect -> {
                assertThat(defect.offset()).isEqualTo(text.indexOf(';'));
                assertThat(defect.check()).isEqualTo("gap grammar");
                assertThat(defect.getMessage()).isEqualTo("no grammar for ERRONEOUS");
            }
        );
    }

    @Test
    void rejectsAnUnassignedTokenAfterMatchingTheParsedTree() {
        String text = "class T {}";
        JavacReader.Parsed parsed = JavacReader.parse(text, "T.java", OptionalInt.empty());
        Spans.Built model = Spans.build(text, parsed.unit(), parsed.positions());
        Token unassigned = new Token(TokenKind.OPERATOR, text.length(), text.length(), "?", "?");
        unassigned.owner(model.root());
        model.tokens().add(unassigned);

        assertThatThrownBy(() -> GapParser.parse(model, new TreeMap<>())).isInstanceOfSatisfying(
            LayerDefect.class,
            defect -> {
                assertThat(defect.offset()).isEqualTo(text.length());
                assertThat(defect.getMessage()).isEqualTo("no role for '?' in COMPILATION_UNIT");
            }
        );
    }

    @Test
    void abbreviatesAnOverlongListOfUnmatchedGrammarItems() {
        String text = "class T {}";
        JavacReader.Parsed parsed = JavacReader.parse(text, "T.java", OptionalInt.empty());
        Spans.Built model = Spans.build(text, parsed.unit(), parsed.positions());
        for (int i = 0; i < 50; i++) {
            model.root().gapTokens().add(new Token(TokenKind.OPERATOR, text.length(), text.length(), "?", "?"));
        }

        assertThatThrownBy(() -> GapParser.parse(model, new TreeMap<>())).isInstanceOfSatisfying(
            LayerDefect.class,
            defect -> {
                assertThat(defect.getMessage()).startsWith("COMPILATION_UNIT [").endsWith(" ...]");
                assertThat(defect.getMessage().length()).isLessThan(230);
            }
        );
    }

    private static Token token(int start, int end) {
        return new Token(TokenKind.WHITESPACE, start, end, " ".repeat(end - start), " ".repeat(end - start));
    }

    /**
     * Three distinct trees.
     */
    private static List<? extends Tree> trees() {
        JavacReader.Parsed parsed = JavacReader.parse("class T { int a; int b; }", "T.java", OptionalInt.empty());
        CompilationUnitTree unit = parsed.unit();
        ClassTree type = (ClassTree) unit.getTypeDecls().get(0);
        List<Tree> trees = new ArrayList<>();
        trees.add(unit);
        trees.addAll(type.getMembers());
        return trees;
    }
}
