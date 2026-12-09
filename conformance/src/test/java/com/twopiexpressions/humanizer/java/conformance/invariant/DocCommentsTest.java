// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.conformance.invariant;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.conformance.source.Javac;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DocCommentsTest {

    private static final String SOURCE = """
        /** Type. */
        class T {
            /** Field. */
            int a, b;
            /// Method
            /// one.
            void m(int x) {}
            /** Overload. */
            void m(String s) {}
            void undocumented() {}
        }
        """;

    @Test
    void keysDocCommentsByDeclaration() {
        assertThat(DocComments.of(Javac.parse(SOURCE, 25, "T.java"))).isEqualTo(
            Map.of(
                "/class T#1",                    "Type.",
                "/class T#1/variable a#1",       "Field.",
                "/class T#1/variable b#1",       "Field.",
                "/class T#1/method m(int)#1",    "Method one.",
                "/class T#1/method m(String)#1", "Overload."
            )
        );
    }

    @Test
    void aDocCommentMovedToAnotherDeclarationChangesTheMap() {
        String moved = SOURCE.replace(
            "/** Overload. */\n    void m(String s) {}\n    void", "void m(String s) {}\n    /** Overload. */\n    void"
        );

        assertThat(DocComments.of(Javac.parse(moved, 25, "T.java")))
        .containsEntry("/class T#1/method undocumented()#1", "Overload.")
        .doesNotContainKey("/class T#1/method m(String)#1");
    }
}
