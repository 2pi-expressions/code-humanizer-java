// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.source.Comment;
import com.twopiexpressions.humanizer.java.conformance.source.JavaLexer;
import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import com.twopiexpressions.humanizer.java.conformance.source.Lexed;
import com.twopiexpressions.humanizer.java.conformance.source.ParsedSource;
import java.util.List;
import org.junit.jupiter.api.Test;

class LexerCrossCheckTest {

    @Test
    void agreesWithJavacOnDocCommentsOfEveryShape() {
        String source = """
            /** Type. */
            @Deprecated
            class T {
                /// Markdown
                /// run.
                int a, b;

                /** Doc. */ // note
                void m() {}

                /// Separated run.

                /// Last run.
                void n() {}

                /**/ int c;

                /** Trailing stars. **/
                int d;

                enum E {
                    /** Constant. */
                    A,
                    B
                }
            }
            """;

        assertThat(LexerCrossCheck.check(Javac.parse(source, 25, "T.java"), JavaLexer.lex(source))).isEmpty();
    }

    @Test
    void acceptsCommentsBetweenConcatenatedLiterals() {
        String source = "class T {\n    String s = \"a\" // note\n        + /* inline */ \"b\";\n}\n";

        assertThat(LexerCrossCheck.check(Javac.parse(source, 25, "T.java"), JavaLexer.lex(source))).isEmpty();
    }

    @Test
    void reportsACommentOverlappingAnIdentifier() {
        String source = "class T { int value = other; }";
        int at = source.indexOf("other");
        Lexed bogus = new Lexed(List.of(new Comment(Comment.Kind.BLOCK, at, at + 5, "/*x*/")), List.of());

        assertThat(LexerCrossCheck.check(Javac.parse(source, 25, "T.java"), bogus))
        .hasValueSatisfying(problem -> assertThat(problem).contains("IDENTIFIER"));
    }

    @Test
    void reportsOnlyTheFirstOverlapAndShortensALongToken() {
        String literal = "\"" + "x".repeat(70) + "\"";
        String source = "class T { String s = " + literal + "; int v = other; }";
        int from = source.indexOf(literal);
        int to = source.indexOf("other") + "other".length();
        Lexed bogus = new Lexed(List.of(new Comment(Comment.Kind.BLOCK, from, to, "/*x*/")), List.of());

        assertThat(LexerCrossCheck.check(Javac.parse(source, 25, "T.java"), bogus)).hasValue(
            "a lexer comment overlaps STRING_LITERAL '" + literal.substring(0, 57) + "...' at offset " + from
        );
    }

    @Test
    void reportsTheFirstDocCommentTheLexerReadsDifferently() {
        String source = "class T {\n    /** Doc. */\n    void m() {}\n\n    /** Next. */\n    void n() {}\n}\n";
        int at = source.indexOf("/** Doc. */");
        Comment other = new Comment(Comment.Kind.DOC, at, at + "/** Doc. */".length(), "/** Elsewhere. */");

        assertThat(LexerCrossCheck.check(Javac.parse(source, 25, "T.java"), new Lexed(List.of(other), List.of())))
        .hasValue("javac's doc comment for METHOD at offset 30 is 'Doc.', the lexer's is 'Elsewhere.'");
    }

    @Test
    void findsNoAttachedDocWhenCodeSeparatesItFromTheDeclaration() {
        String text = "/** Doc. */ int a; void m() {}";
        List<Comment> comments = List.of(new Comment(Comment.Kind.DOC, 0, 11, "/** Doc. */"));

        assertThat(LexerCrossCheck.attachedDoc(text, comments, text.indexOf("void"))).isNull();
        assertThat(LexerCrossCheck.attachedDoc(text, comments, text.indexOf("int"))).isEqualTo(" Doc. ");
    }

    @Test
    void reportsADocCommentTheLexerMissed() {
        String source = "class T {\n    /** Doc. */\n    void m() {}\n}\n";
        ParsedSource parsed = Javac.parse(source, 25, "T.java");

        assertThat(LexerCrossCheck.check(parsed, new Lexed(List.of(), List.of())))
        .hasValueSatisfying(problem -> assertThat(problem).contains("missing"));
    }
}
