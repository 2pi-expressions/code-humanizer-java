// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class SyntaxTest {

    private static final String CRLF = "class T {\r\n\tvoid m() { a(); }\r\n\tvoid a() {}\r\n}";

    @Test
    void readsEveryFeatureCorpusFileAndRebuildsItsBytes() throws IOException {
        for (Path file : SpansTest.featureFiles()) {
            byte[] bytes = Files.readAllBytes(file);
            SourceModel model = Models.read(bytes, file.getFileName().toString());

            assertThat(model.bytes()).as(file.toString()).isEqualTo(bytes);
        }
    }

    @Test
    void declinesBytesThatAreNotValidUtf8() {
        Outcome outcome = Syntax.read(new byte[] { 'c', (byte) 0xC3, 'x' }, ReadOptions.of("T.java"));

        assertThat(outcome).isEqualTo(new Outcome.Declined("not valid UTF-8"));
    }

    @Test
    void declinesWhatJavacRejects() {
        Outcome outcome = Syntax.read(
            "class T { int x = ; }".getBytes(StandardCharsets.UTF_8), ReadOptions.of("T.java")
        );

        assertThat(outcome).isInstanceOf(Outcome.Declined.class);
        assertThat(((Outcome.Declined) outcome).reason()).startsWith("javac: 1: ");
    }

    @Test
    void reportsLinesColumnsIndentationAndLineTerminators() {
        SourceModel model = Models.read(CRLF);
        int call = model.text().indexOf("a();");

        assertThat(model.line(call)).isEqualTo(2);
        assertThat(model.column(call)).isEqualTo(13);
        assertThat(model.indentationAt(call)).isEqualTo("\t");
        assertThat(model.lineTerminatorAt(call)).isEqualTo("\r\n");
        assertThat(model.restOfLine(call)).isEqualTo("a(); }");
        assertThat(model.lineTerminatorAt(model.text().length() - 1)).isEqualTo("\n");
    }

    @Test
    void usesPhysicalLinesForDiagnosticExcerptsAndClampsOutOfRangePositions() {
        String source = "one\r\n\rnext\n";

        assertThat(Syntax.diagnostic(source, -8, "outside")).isEqualTo(new Outcome.Diagnostic(1, 1, "one", "outside"));
        assertThat(Syntax.diagnostic(source, 5, "blank")).isEqualTo(new Outcome.Diagnostic(2, 1, "", "blank"));
        assertThat(Syntax.diagnostic(source, 8, "inside")).isEqualTo(new Outcome.Diagnostic(3, 3, "next", "inside"));
        assertThat(Syntax.diagnostic(source, 25, "end")).isEqualTo(new Outcome.Diagnostic(4, 1, "", "end"));
    }

    @Test
    void findsTheFirstAndLastTokensOfATree() {
        SourceModel model = Models.read("class T {\n    int x = 1; // c\n}\n");
        var field = ((com.sun.source.tree.ClassTree) model.unit().getTypeDecls().get(0)).getMembers().get(0);

        assertThat(model.firstToken(field).value()).isEqualTo("int");
        assertThat(model.lastToken(field).value()).isEqualTo(";");
        assertThat(model.nextSignificant(model.lastToken(field)).value()).isEqualTo("}");
        assertThat(model.previousSignificant(model.firstToken(field)).value()).isEqualTo("{");
        assertThat(model.previousSignificant(model.firstToken(model.unit()))).isNull();
    }

    @Test
    void carriesReservedFileNameCharactersThroughTheCompilerSourceUri() {
        String fileName = "Order #1 & copy.java";
        SourceModel model = Models.read("class Order {}\n".getBytes(StandardCharsets.UTF_8), fileName);

        assertThat(model.unit().getSourceFile().toUri().getPath()).endsWith(fileName);
        assertThat(model.unit().getSourceFile().toUri().getFragment()).isNull();
    }

    @Test
    void rejectsFileNameThatCannotFormADiagnosticUri() {
        byte[] source = "class T {}\n".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> Syntax.read(source, ReadOptions.of("/")))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("Not a usable file name: /")
        .hasCauseInstanceOf(java.net.URISyntaxException.class);
    }

    @Test
    void editsWhitespaceAndReadsTheResult() {
        SourceModel model = Models.read("class T {\n    int x;\n}\n");
        int space = model.text().indexOf(" x");

        Outcome outcome = model.edit(List.of(new Edit(space, space + 1, "  ")));

        assertThat(outcome).isInstanceOf(Outcome.Read.class);
        assertThat(((Outcome.Read) outcome).model().text()).isEqualTo("class T {\n    int  x;\n}\n");
    }

    @Test
    void rejectsAnEditInsideAToken() {
        SourceModel model = Models.read("class T {\n    int x;\n}\n");
        int keyword = model.text().indexOf("int");

        assertThatThrownBy(() -> model.edit(List.of(new Edit(keyword + 1, keyword + 2, "")))).isInstanceOf(
            IllegalArgumentException.class
        );
        assertThatThrownBy(() -> model.edit(List.of(new Edit(keyword, keyword + 1, ""))))
        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("inside a token");
    }

    @Test
    void keepsAnIndentOnlyFileAndRefusesTreesFromOtherSourceModels() {
        SourceModel whitespace = Models.read(" \t  ");
        SourceModel declaration = Models.read("class T {}\n");

        assertThat(whitespace.indentationAt(0)).isEqualTo(" \t  ");
        assertThat(whitespace.source().text()).isEqualTo(" \t  ");

        assertThatThrownBy(() -> whitespace.firstToken(declaration.unit()))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("The tree has no text: COMPILATION_UNIT");
    }

    @Test
    void rejectsOverlappingAndOutOfBoundsEditsBeforeChangingTheSource() {
        SourceModel model = Models.read(CRLF);
        int call = CRLF.indexOf("a();");
        Edit replaceCall = new Edit(call, call + 4, "b();");
        Edit overlapping = new Edit(call + 1, call + 4, "();");

        assertThatThrownBy(() -> model.edit(List.of(replaceCall, overlapping))).isInstanceOf(
            IllegalArgumentException.class
        );
        assertThatThrownBy(() -> model.edit(List.of(Edit.insert(CRLF.length() + 1, "\n")))).isInstanceOf(
            IllegalArgumentException.class
        );
        assertThatThrownBy(() -> new Edit(-1, 0, "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Edit(2, 1, "")).isInstanceOf(IllegalArgumentException.class);
        assertThat(model.text()).isEqualTo(CRLF);
    }

    @Test
    void keepsTheByteOrderMarkThroughAnEdit() {
        byte[] bytes = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'c', 'l', 'a', 's', 's', ' ', 'T', ' ', '{', '}' };
        SourceModel model = Models.read(bytes, "T.java");

        SourceModel edited = ((Outcome.Read) model.edit(List.of(Edit.insert(model.text().length(), "\n")))).model();

        assertThat(edited.bytes()).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        assertThat(edited.text()).isEqualTo("class T {}\n");
    }
}
