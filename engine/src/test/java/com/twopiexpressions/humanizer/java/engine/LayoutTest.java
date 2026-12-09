// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.tuple;

import com.twopiexpressions.humanizer.java.syntax.Token;
import java.util.List;
import org.junit.jupiter.api.Test;

class LayoutTest {

    @Test
    void describesEachLine() {
        Layout layout = Texts.layout("class T {\r\n\t/* a\n\t b */ int x;\n\n}");

        assertThat(layout.lines()).extracting(
            Layout.Line::number, Layout.Line::indentation, Layout.Line::insideToken, Layout.Line::hasCode
        )
        .containsExactly(
            tuple(1, "", false, true),
            tuple(2, "\t", false, false),
            tuple(3, "\t ", true, true),
            tuple(4, "", false, false),
            tuple(5, "", false, true)
        );

        assertThat(layout.line(3).first().value()).isEqualTo("int");
        assertThat(layout.line(3).last().value()).isEqualTo(";");
        assertThat(layout.line(1).codeStarts()).isTrue();
        assertThat(layout.line(2).codeStarts()).isFalse();
        assertThat(layout.line(3).codeStarts()).isFalse();
        assertThat(layout.line(4).isBlank(layout.text())).isTrue();
        assertThat(layout.line(4).codeStarts()).isFalse();
    }

    @Test
    void detectsCodeAfterALeadingCommentOnTheSameLine() {
        Layout layout = Texts.layout("class T {\n    /* unit */ int width;\n    int height;\n}\n");

        assertThat(layout.line(2).first().value()).isEqualTo("int");
        assertThat(layout.line(2).codeStarts()).isFalse();
        assertThat(layout.line(3).codeStarts()).isTrue();
    }

    @Test
    void measuresIndentationAndLengthInColumns() {
        Layout spaces = Texts.layout("class T {\n}\n");
        Layout tabs = new Layout(
            Texts.model("class T {\n}\n"), Texts.BASE.withIndentation(Configuration.Indent.ofTab(), 0)
        );

        assertThat(spaces.width("\t ")).isEqualTo(5);
        assertThat(spaces.width("  \t")).isEqualTo(4);
        assertThat(tabs.width("\t\t")).isEqualTo(8);
        assertThat(tabs.indentation(9)).isEqualTo("\t\t ");
        assertThat(spaces.indentation(6)).isEqualTo("      ");
        assertThat(spaces.length(spaces.line(1))).isEqualTo(9);
    }

    @Test
    void matchesBracketsIntoBlocks() {
        Layout layout = Texts.layout((
            "class T<X> {\n" +
            "    int[] m(java.util.List<String> a) {\n" +
            "        return a.size() < 2 ? new int[0] : null;\n" +
            "    }\n" +
            "}\n"
        ));

        assertThat(layout.blocks()).extracting(
            block -> block.open().value() + block.close().value(), Layout.Block::openLine, Layout.Block::closeLine
        )
        .containsExactly(
            tuple("<>", 1, 1),
            tuple("{}", 1, 5),
            tuple("[]", 2, 2),
            tuple("()", 2, 2),
            tuple("<>", 2, 2),
            tuple("{}", 2, 4),
            tuple("()", 3, 3),
            tuple("[]", 3, 3)
        );

        Token comparison = layout.significant().stream().filter(
            token -> token.value().equals("<") && layout.opened(token) == null
        ).findFirst().orElseThrow();
        assertThat(comparison.start()).isGreaterThan(layout.text().indexOf("size"));
    }

    @Test
    void rejectsInconsistentDelimiterSequences() {
        Layout layout = Texts.layout("class T<X> { int[] values() { return null; } }");
        Token brace = layout.blocks().get(layout.blocks().size() - 1).close();
        Token parenthesis = (
            layout.blocks().stream().map(Layout.Block::close)
            .filter(token -> token.value().equals(")")).findFirst().orElseThrow()
        );

        assertUnmatched(layout, List.of(brace));
        assertUnmatched(layout, List.of(layout.blocks().getFirst().open()));
        for (Layout.Block block : layout.blocks()) {
            Token wrongCloser = block.close().value().equals("}") ? parenthesis : brace;
            if (block.open().start() < wrongCloser.start()) {
                assertUnmatched(layout, List.of(block.open(), wrongCloser));
            }
        }
    }

    private static void assertUnmatched(Layout layout, List<Token> tokens) {
        Token unmatched = tokens.getLast();

        assertThatIllegalStateException().isThrownBy(() -> Layout.matchBlocks(layout.model(), tokens))
        .withMessage("Unmatched '%s' at offset %d", unmatched.value(), unmatched.start());
    }
}
