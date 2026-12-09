// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.util.List;
import org.junit.jupiter.api.Test;

class JavadocTest {

    private static final Engine ENGINE = new Engine(Texts.BASE, Javadoc.rules());

    @Test
    void spreadsAOneLineCommentOverThreeLines() {
        String text = "class T {\n    /** The name. */\n    String name;\n}\n";

        assertThat(repair(text)).isEqualTo("class T {\n    /**\n     * The name.\n     */\n    String name;\n}\n");
    }

    @Test
    void dropsTheDecorativeAsterisksOfAOneLineComment() {
        String text = (
            "class T {\n" +
            "    /***** stars *****/\n" +
            "    int stars;\n" +
            "\n" +
            "    /**\n" +
            "     * Doc.\n" +
            "     **\n" +
            "     ** More.\n" +
            "     */\n" +
            "    int more;\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    /**\n" +
                "     * stars\n" +
                "     */\n" +
                "    int stars;\n" +
                "\n" +
                "    /**\n" +
                "     * Doc.\n" +
                "     *\n" +
                "     * More.\n" +
                "     */\n" +
                "    int more;\n" +
                "}\n"
            )
        );
    }

    @Test
    void givesEachLineItsMarginAndKeepsPreformattedText() {
        String text = (
            "class T {\n" +
            "    /** Runs.\n" +
            "  *\n" +
            "     *<pre>\n" +
            "     *   go();\n" +
            "     *</pre>\n" +
            "       more text\n" +
            "     * the end. */\n" +
            "    void run() {\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    /**\n" +
                "     * Runs.\n" +
                "     *\n" +
                "     * <pre>\n" +
                "     *   go();\n" +
                "     *</pre>\n" +
                "     * more text\n" +
                "     * the end.\n" +
                "     */\n" +
                "    void run() {\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void acceptsTheConventionalShape() {
        String text = (
            "class T {\n" +
            "    /**\n" +
            "     * Runs.\n" +
            "     *\n" +
            "     * @param a the first\n" +
            "     */\n" +
            "    void run(int a) {\n" +
            "    }\n" +
            "\n" +
            "    /**/\n" +
            "    void go(int b) {\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
    }

    @Test
    void alignsBlockDocumentationWithAnAnnotatedNestedMemberAndPreservesTheExample() {
        String text = """
            class T {
                static class Nested {
                  /**
                   * Example.
                   * <pre>
                   *   one();
                   *     two();
                   * </pre>
                   */
                    @Deprecated
                    void run() {
                    }
                }
            }
            """.replace("\n", "\r\n");
        var result = ENGINE.repair(Texts.model(text));

        assertThat(ENGINE.check(Texts.model(text))).extracting(Finding::rule).containsExactly(Javadoc.SHAPE);
        assertThat(result.model().text()).isEqualTo(
            text.replace("      /**", "        /**").replace("       *", "         *")
        );
        assertThat(result.remaining()).isEmpty();
        assertThat(ENGINE.repair(result.model()).changed()).isFalse();
    }

    @Test
    void alignsMarkdownWithoutChangingTextAfterTheSlashes() {
        String text = "class T {\n  /// Example.\n      ///   code\n    int value;\n}\n";
        var result = ENGINE.repair(Texts.model(text));

        assertThat(result.model().text()).isEqualTo("class T {\n    /// Example.\n    ///   code\n    int value;\n}\n");
        assertThat(result.remaining()).isEmpty();
        assertThat(ENGINE.repair(result.model()).changed()).isFalse();
    }

    @Test
    void preservesDocumentationAlreadyAtTheDeclarationsVisualIndentation() {
        String text = (
            "class T {\n    /**\n     * Description.\n     */\n\tint block;\n"
            + "    /// Description.\n\tint markdown;\n}\n"
        );
        var config = Texts.BASE.toBuilder().indent(Configuration.Indent.ofTab()).build();
        var engine = new Engine(config, Javadoc.rules());

        assertThat(engine.check(Texts.model(text))).isEmpty();
        assertThat(engine.repair(Texts.model(text)).changed()).isFalse();
    }

    @Test
    void reportsMissingParamAndThrowsTagsWithoutRepairingThem() {
        String text = (
            "class T {\n    /**\n     * Runs.\n     *\n     * @param a the first\n     */\n"
            + "    private <V> void run(int a, int b) throws java.io.IOException {\n    }\n}\n"
        );

        List<Finding> findings = ENGINE.check(Texts.model(text));

        assertThat(findings).extracting(Finding::message).containsExactly(
            "The documentation comment has no '@param b' tag",
            "The documentation comment has no '@param <V>' tag",
            "The documentation comment has no '@throws IOException' tag"
        );
        assertThat(findings).extracting(Finding::repairable).containsOnly(false);
    }

    @Test
    void checksRecordComponentsAndLeavesInheritedDocumentationAlone() {
        String text = (
            "/**\n" +
            " * A point.\n" +
            " *\n" +
            " * @param x across\n" +
            " */\n" +
            "record T<N extends Comparable<N>>(int x, java.util.List<N> y) {\n" +
            "    /**\n" +
            "     * Checks the components.\n" +
            "     */\n" +
            "    T {\n" +
            "    }\n" +
            "\n" +
            "    /**\n" +
            "     * {@inheritDoc}\n" +
            "     */\n" +
            "    public String toString(int a) {\n" +
            "        return \"\";\n" +
            "    }\n" +
            "\n" +
            "    /**\n" +
            "     * Equal.\n" +
            "     */\n" +
            "    @Override\n" +
            "    public boolean equals(Object other) {\n" +
            "        return false;\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(ENGINE.check(Texts.model(text))).extracting(Finding::message).containsExactly(
            "The documentation comment has no '@param y' tag",
            "The documentation comment has no '@param <N>' tag"
        );
    }

    @Test
    void readsTheTagsOfMarkdownComments() {
        String text = (
            "class T {\n    /// Runs.\n    ///\n    /// @param a the first\n    void run(int a, int b) {\n    }\n}\n"
        );

        assertThat(ENGINE.check(Texts.model(text))).extracting(Finding::message)
        .containsExactly("The documentation comment has no '@param b' tag");
    }

    @Test
    void convertsToMarkdownOnDemand() {
        String text = (
            "class T {\n" +
            "    /**\n" +
            "     * Runs {@code go()} with {@link java.util.List#of() a list}.\n" +
            "     * <p>\n" +
            "     * Then <em>stops</em>:\n" +
            "     * <ul>\n" +
            "     * <li>one\n" +
            "     * <li>two\n" +
            "     * </ul>\n" +
            "     * <pre>{@code\n" +
            "     *   go();\n" +
            "     * }</pre>\n" +
            "     *\n" +
            "     * @param a the first\n" +
            "     */\n" +
            "    void run(int a) {\n" +
            "    }\n" +
            "}\n"
        );
        Engine markdown = new Engine(
            Texts.BASE.toBuilder().javadocForm(Configuration.JavadocForm.MARKDOWN).build(), Javadoc.rules()
        );

        assertThat(markdown.repair(Texts.model(text)).model().text()).isEqualTo(
            (
                "class T {\n" +
                "    /// Runs `go()` with [a list][java.util.List#of()].\n" +
                "    ///\n" +
                "    /// Then _stops_:\n" +
                "    ///\n" +
                "    /// - one\n" +
                "    /// - two\n" +
                "    /// ```\n" +
                "    ///   go();\n" +
                "    /// ```\n" +
                "    ///\n" +
                "    /// @param a the first\n" +
                "    void run(int a) {\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void convertsToHtmlOnDemand() {
        String text = (
            "class T {\n" +
            "    /// Runs `go()` with [java.util.List].\n" +
            "    ///\n" +
            "    /// Then **stops**.\n" +
            "    ///\n" +
            "    /// @param a the first\n" +
            "    void run(int a) {\n" +
            "    }\n" +
            "}\n"
        );
        Engine block = new Engine(
            Texts.BASE.toBuilder().javadocForm(Configuration.JavadocForm.BLOCK).build(), Javadoc.rules()
        );

        assertThat(block.repair(Texts.model(text)).model().text()).isEqualTo(
            (
                "class T {\n" +
                "    /**\n" +
                "     * Runs {@code go()} with {@link java.util.List}.\n" +
                "     *\n" +
                "     * <p>Then <b>stops</b>.\n" +
                "     *\n" +
                "     * @param a the first\n" +
                "     */\n" +
                "    void run(int a) {\n" +
                "    }\n" +
                "}\n"
            )
        );
    }

    @Test
    void refusesToConvertACommentWithAnEarlyBlockTerminator() {
        String source = """
            class T {
                /// Shows a literal closing marker.
                /// ```java
                /// String end = "*/";
                /// ```
                void first() {
                }

                /// Shows a closing marker written with a Unicode escape.
                /// The marker is `*\\u002f`.
                void second() {
                }
            }
            """;
        Engine block = new Engine(
            Texts.BASE.toBuilder().javadocForm(Configuration.JavadocForm.BLOCK).build(), Javadoc.rules()
        );

        assertThat(block.repair(Texts.model(source)).model().text()).isEqualTo(source);
        assertThat(block.check(Texts.model(source))).hasSize(2).allSatisfy(finding -> {
            assertThat(finding.rule()).isEqualTo(Javadoc.FORM);
            assertThat(finding.repairable()).isFalse();
            assertThat(finding.message()).contains("would end a block documentation comment");
        });
    }

    private static String repair(String text) {
        return ENGINE.repair(Texts.model(text)).model().text();
    }
}
