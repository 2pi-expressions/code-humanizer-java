// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import org.junit.jupiter.api.Test;

class GapLexerTest {

    @Test
    void lexesEachKind() {
        String gap = " \t/* b */ // l\r\n/** d */ if x ( ";

        assertThat(lex(gap)).extracting(Token::kind, Token::text).containsExactly(
            tuple(TokenKind.WHITESPACE, " \t"),
            tuple(TokenKind.BLOCK_COMMENT, "/* b */"),
            tuple(TokenKind.WHITESPACE, " "),
            tuple(TokenKind.LINE_COMMENT, "// l"),
            tuple(TokenKind.LINE_TERMINATOR, "\r\n"),
            tuple(TokenKind.DOC_COMMENT, "/** d */"),
            tuple(TokenKind.WHITESPACE, " "),
            tuple(TokenKind.KEYWORD, "if"),
            tuple(TokenKind.WHITESPACE, " "),
            tuple(TokenKind.IDENTIFIER, "x"),
            tuple(TokenKind.WHITESPACE, " "),
            tuple(TokenKind.OPERATOR, "("),
            tuple(TokenKind.WHITESPACE, " ")
        );
    }

    @Test
    void readsTheEmptyStarCommentAsADocComment() {
        assertThat(lex("/**/")).extracting(Token::kind).containsExactly(TokenKind.DOC_COMMENT);
    }

    @Test
    void lexesEachMarkdownLineAsOneToken() {
        assertThat(lex("/// one\n    /// two\n/// at EOF")).extracting(Token::kind, Token::text).containsExactly(
            tuple(TokenKind.MARKDOWN_COMMENT, "/// one"),
            tuple(TokenKind.LINE_TERMINATOR, "\n"),
            tuple(TokenKind.WHITESPACE, "    "),
            tuple(TokenKind.MARKDOWN_COMMENT, "/// two"),
            tuple(TokenKind.LINE_TERMINATOR, "\n"),
            tuple(TokenKind.MARKDOWN_COMMENT, "/// at EOF")
        );
    }

    @Test
    void translatesUnicodeEscapesAndKeepsRawText() {
        List<Token> tokens = lex("\\u002F\\u002F comment\n\\u0061b");

        assertThat(tokens).extracting(Token::kind, Token::text, Token::value).containsExactly(
            tuple(TokenKind.LINE_COMMENT, "\\u002F\\u002F comment", "// comment"),
            tuple(TokenKind.LINE_TERMINATOR, "\n", "\n"),
            tuple(TokenKind.IDENTIFIER, "\\u0061b", "ab")
        );
    }

    @Test
    void joinsNonSealedIntoOneKeyword() {
        assertThat(lex("non-sealed class")).extracting(Token::kind, Token::text).containsExactly(
            tuple(TokenKind.KEYWORD, "non-sealed"),
            tuple(TokenKind.WHITESPACE, " "),
            tuple(TokenKind.KEYWORD, "class")
        );
    }

    @Test
    void lexesEachClosingAngleBracketAloneOutsideOperatorGaps() {
        assertThat(lex(">>")).extracting(Token::text).containsExactly(">", ">");
        assertThat(GapLexer.lex(">>=", 0, 3, true)).extracting(Token::text).containsExactly(">>=");
    }

    @Test
    void describesUnassignedTokensAndTheirGrammarRole() {
        Token token = lex("  amount").get(1);

        assertThat(token.toString()).isEqualTo("IDENTIFIER[2,8) 'amount'");

        SourceModel model = Models.read("class T { int amount; }");
        Token member = model.tokens().stream().filter(part -> part.value().equals("amount")).findFirst().orElseThrow();

        assertThat(member.role()).isNotNull();
        assertThat(member.toString()).isEqualTo("IDENTIFIER[14,20) " + member.role() + " 'amount'");
    }

    @Test
    void lexesAFinalControlZ() {
        assertThat(lex("\n\u001a")).extracting(Token::kind).containsExactly(
            TokenKind.LINE_TERMINATOR, TokenKind.CONTROL_Z
        );
    }

    @Test
    void keepsFormFeedAndCarriageReturnsAsDistinctRawTrivia() {
        assertThat(lex("\f \t\f// comment\rnext")).extracting(Token::kind, Token::text, Token::start)
        .containsExactly(
            tuple(TokenKind.WHITESPACE, "\f \t\f", 0),
            tuple(TokenKind.LINE_COMMENT, "// comment", 4),
            tuple(TokenKind.LINE_TERMINATOR, "\r", 14),
            tuple(TokenKind.IDENTIFIER, "next", 15)
        );

        assertThatThrownBy(() -> lex("\u001a\n")).isInstanceOfSatisfying(
            LayerDefect.class,
            defect -> {
                assertThat(defect.offset()).isZero();
                assertThat(defect.getMessage()).isEqualTo("unexpected character '\\u001a'");
            }
        );
    }

    @Test
    void treatsNonSealedAsOneKeywordOnlyAtAnIdentifierBoundary() {
        assertThat(lex("non-sealedExtra non - sealed non-sealed")).filteredOn(token -> !token.isTrivia())
        .extracting(Token::kind, Token::value).containsExactly(
            tuple(TokenKind.IDENTIFIER, "non"),
            tuple(TokenKind.OPERATOR, "-"),
            tuple(TokenKind.IDENTIFIER, "sealedExtra"),
            tuple(TokenKind.IDENTIFIER, "non"),
            tuple(TokenKind.OPERATOR, "-"),
            tuple(TokenKind.IDENTIFIER, "sealed"),
            tuple(TokenKind.KEYWORD, "non-sealed")
        );
    }

    @Test
    void mapsRepeatedUnicodeEscapesAndKeepsMalformedRawFragments() {
        String raw = "prefix\\uuu0041\\u000d\\\\u0042\\u03xy\\uuu\\suffix";
        int from = raw.indexOf('\\');
        int through = raw.indexOf("suffix");
        var translation = GapLexer.Translation.of(raw, from, through);

        assertThat(translation.chars()).isEqualTo("A\r\\\\u0042\\u03xy\\uuu\\");
        assertThat(translation.raw(0)).isEqualTo(from);
        assertThat(translation.raw(1)).isEqualTo(raw.indexOf("\\u000d"));
        assertThat(translation.raw(2)).isEqualTo(raw.indexOf("\\\\u0042"));
        assertThat(translation.raw(translation.chars().length())).isEqualTo(through);

        String truncated = "\\uuu";
        var tail = GapLexer.Translation.of(truncated, 0, truncated.length());
        assertThat(tail.chars()).isEqualTo(truncated);
        assertThat(tail.rawOffsets()).containsExactly(0, 1, 2, 3, 4);
    }

    @Test
    void rejectsADigitAQuoteAndAnUnterminatedComment() {
        assertThatThrownBy(() -> lex(" 1")).isInstanceOfSatisfying(
            LayerDefect.class,
            defect -> {
                assertThat(defect).hasMessageContaining("'1'");
                assertThat(defect.offset()).isEqualTo(1);
            }
        );
        assertThatThrownBy(() -> lex("\"")).isInstanceOf(LayerDefect.class);
        assertThatThrownBy(() -> lex("/* open")).isInstanceOf(LayerDefect.class).hasMessage("unterminated comment");
    }

    @Test
    void lexesAGapInsideALargerText() {
        String text = "abc /* x */ def";

        assertThat(GapLexer.lex(text, 3, 12, false)).extracting(Token::start, Token::end).containsExactly(
            tuple(3, 4),
            tuple(4, 11),
            tuple(11, 12)
        );
    }

    private static List<Token> lex(String gap) {
        return GapLexer.lex(gap, 0, gap.length(), false);
    }
}
