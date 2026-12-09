// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class JavaLexerTest {

    @Test
    void commentMarkersInsideLiteralsAreNotComments() {
        Lexed lexed = JavaLexer.lex("String s = \"// not /* a comment\"; char c = '/';");

        assertThat(lexed.comments()).isEmpty();
        assertThat(lexed.literals()).extracting(Literal::kind).containsExactly(
            Literal.Kind.STRING, Literal.Kind.CHARACTER
        );
    }

    @Test
    void escapedQuotesDoNotEndLiterals() {
        Lexed lexed = JavaLexer.lex("char q = '\\''; String s = \"\\\"// still a string\"; // real");

        assertThat(texts(lexed)).containsExactly("// real");
    }

    @Test
    void textBlocksHideCommentMarkers() {
        String source = "String s = \"\"\"\n    /* x */ \\\"\"\" // y\n    \"\"\"; // z";
        Lexed lexed = JavaLexer.lex(source);

        assertThat(texts(lexed)).containsExactly("// z");
        assertThat(lexed.literals()).extracting(Literal::kind).containsExactly(Literal.Kind.TEXT_BLOCK);
        assertThat(lexed.insideTextBlock(source.indexOf("/* x"))).isTrue();
        assertThat(lexed.insideTextBlock(source.indexOf("// z"))).isFalse();
    }

    @Test
    void unicodeEscapesCanSpellCommentMarkers() {
        String source = "int x; \\u002F\\u002F hidden";
        Lexed lexed = JavaLexer.lex(source);

        assertThat(lexed.comments()).containsExactly(new Comment(Comment.Kind.LINE, 7, source.length(), "// hidden"));
    }

    @Test
    void anEscapedLineFeedEndsALineComment() {
        Lexed lexed = JavaLexer.lex("// a\\u000aint y;");

        assertThat(lexed.comments()).containsExactly(new Comment(Comment.Kind.LINE, 0, 4, "// a"));
    }

    @Test
    void anEscapedBackslashDoesNotStartAUnicodeEscape() {
        assertThat(JavaLexer.lex("x \\\\u002F\\\\u002F y").comments()).isEmpty();
    }

    @Test
    void keepsRawOffsetsThroughRepeatedAndMalformedUnicodeEscapes() {
        String escaped = "\\uuuu002f\\u002f note\\u000d";
        String malformed = "// \\u03xy \\u0\\";
        String source = escaped + malformed;

        assertThat(JavaLexer.lex(source).comments()).containsExactly(
            new Comment(Comment.Kind.LINE, 0, escaped.indexOf("\\u000d"), "// note"),
            new Comment(Comment.Kind.LINE, escaped.length(), source.length(), malformed)
        );
        String incomplete = "// \\uuu";
        assertThat(JavaLexer.lex(incomplete).comments()).containsExactly(
            new Comment(Comment.Kind.LINE, 0, incomplete.length(), incomplete)
        );
    }

    @Test
    void stopsUnclosedQuotesAtTheNextPhysicalLineOrEndOfInput() {
        for (String ending : List.of("\n", "\r")) {
            String fragment = "\"unterminated";
            String source = fragment + ending + "// following comment";
            Lexed lexed = JavaLexer.lex(source);

            assertThat(lexed.literals()).containsExactly(new Literal(Literal.Kind.STRING, 0, fragment.length()));
            assertThat(lexed.comments()).containsExactly(
                new Comment(Comment.Kind.LINE, fragment.length() + 1, source.length(), "// following comment")
            );
        }

        String character = "'\\";
        String block = "\"\"\"\n  unfinished";
        assertThat(JavaLexer.lex(character).literals()).containsExactly(
            new Literal(Literal.Kind.CHARACTER, 0, character.length())
        );
        assertThat(JavaLexer.lex(block).literals()).containsExactly(
            new Literal(Literal.Kind.TEXT_BLOCK, 0, block.length())
        );
    }

    @Test
    void blockCommentsDoNotNest() {
        assertThat(texts(JavaLexer.lex("/* a /* b */ c */"))).containsExactly("/* a /* b */");
    }

    @Test
    void classifiesCommentKinds() {
        Lexed lexed = JavaLexer.lex("/**/ /** d */ /***/ /// m\n//// n\n// l");

        assertThat(lexed.comments()).extracting(Comment::kind).containsExactly(
            Comment.Kind.DOC,
            Comment.Kind.DOC,
            Comment.Kind.DOC,
            Comment.Kind.MARKDOWN,
            Comment.Kind.MARKDOWN,
            Comment.Kind.LINE
        );
    }

    @Test
    void lineCommentsEndBeforeCarriageReturns() {
        assertThat(texts(JavaLexer.lex("// a\r\nint x; // b\r\n"))).containsExactly("// a", "// b");
    }

    @Test
    void anUnterminatedBlockCommentRunsToTheEnd() {
        assertThat(texts(JavaLexer.lex("x /* open"))).containsExactly("/* open");
    }

    @Test
    void knowsWhetherAnOffsetIsInsideABlockComment() {
        String source = "/* a\n   b */ x;";
        Lexed lexed = JavaLexer.lex(source);

        assertThat(lexed.insideBlockComment(source.indexOf("   b"))).isTrue();
        assertThat(lexed.insideBlockComment(0)).isFalse();
        assertThat(lexed.insideBlockComment(source.indexOf("x"))).isFalse();
    }

    @Test
    void distinguishesLiteralAndCommentInteriorsFromAdjacentSource() {
        String source = "/*a*//**doc*/ String a = \"text\"; // line\nString b = \"\"\"\n x\n \"\"\";";
        Lexed lexed = JavaLexer.lex(source);
        int doc = source.indexOf("/**doc");
        int line = source.indexOf("// line");
        int textBlock = source.indexOf("\"\"\"");

        assertThat(lexed.insideBlockComment(doc)).isFalse();
        assertThat(lexed.insideBlockComment(doc + 1)).isTrue();
        assertThat(lexed.insideBlockComment(line + 1)).isFalse();
        assertThat(lexed.insideTextBlock(source.indexOf("text"))).isFalse();
        assertThat(lexed.insideTextBlock(textBlock)).isFalse();
        assertThat(lexed.insideTextBlock(textBlock + 1)).isTrue();

        assertThat(Span.containing(lexed.comments(), doc)).contains(lexed.comments().get(1));
        assertThat(Span.containing(lexed.comments(), doc - 1)).contains(lexed.comments().getFirst());
        assertThat(Span.containing(lexed.comments(), -1)).isEmpty();
        assertThat(Span.containing(lexed.comments(), source.length())).isEmpty();
    }

    private static List<String> texts(Lexed lexed) {
        return lexed.comments().stream().map(Comment::text).toList();
    }
}
