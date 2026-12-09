// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.DocTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.DocSourcePositions;
import com.twopiexpressions.humanizer.java.engine.Configuration.JavadocBlockTagLayout;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Layout;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class JavadocBlockTagsTest {

    private static final Engine ENGINE = engine(120, JavadocBlockTagLayout.AUTO);

    @Test
    void expandsAlignedContinuationsEvenWithRequiredTagsOff() {
        String before = """
            /**
             * Records evidence.
             *
             * @param participantReference observed participant when the evidence identifies one; empty
             *                             exactly for UNKNOWN
             * @throws IllegalArgumentException if a reference is blank or its presence contradicts
             *                                  evidenceKind
             */
            class T {}
            """.replace("\n", "\r\n");
        String after = """
            /**
             * Records evidence.
             *
             * @param participantReference
             *     observed participant when the evidence identifies one; empty exactly for UNKNOWN
             *
             * @throws IllegalArgumentException
             *     if a reference is blank or its presence contradicts evidenceKind
             */
            class T {}
            """.replace("\n", "\r\n");

        assertThat(ENGINE.check(Texts.model(before))).extracting(Finding::rule).containsExactly(
            Javadoc.BLOCK_TAG_LAYOUT
        );
        assertRepair(ENGINE, before, after);
    }

    @Test
    void wrapsConsecutiveExpandedTagsAndPreservesInlineMarkup() {
        var engine = engine(60, JavadocBlockTagLayout.AUTO);
        String before = """
            class T {
                /**
                 * A summary with <pre>  untouched </pre>.
                 *
                 * @param <N> a number type whose arithmetic can be represented without rounding
                 * @param n a value like {@code a  +  b} with {@link String#replace(char, char) a link}
                 * @return a <code>normalized  value</code> when {@code n} rounds to zero
                 * @throws IllegalArgumentException if the value cannot be represented anywhere within the available precision
                 */
                <N> N run(N n) {
                    return n;
                }
            }
            """;
        var model = engine.repair(Texts.model(before)).model();
        assertThat(model.text()).contains(
            (
                "     * @param <N>\n" +
                "     *     a number type whose arithmetic can be represented\n" +
                "     *     without rounding"
            ),
            (
                "     * @param n\n" +
                "     *     a value like {@code a  +  b} with\n" +
                "     *     {@link String#replace(char, char) a link}"
            ),
            (
                "\n" +
                "     *\n" +
                "     * @return\n" +
                "     *     a <code>normalized  value</code> when {@code n}\n" +
                "     *     rounds to zero"
            ),
            "\n     *\n     * @throws IllegalArgumentException\n     *     if the value cannot be represented anywhere",
            "     * A summary with <pre>  untouched </pre>."
        );
        assertThat(engine.check(model)).isEmpty();
        assertThat(engine.repair(model).changed()).isFalse();
    }

    @Test
    void insertsCompactGroupSeparatorsWithoutRewritingFittingTags() {
        String before = """
            /**
             * @param <T> a type
             * @param value   a value
             * @return the value
             * @throws RuntimeException on failure
             */
            class T {}
            """;
        String after = before.replace("\n * @return", "\n *\n * @return").replace("\n * @throws", "\n *\n * @throws");
        assertRepair(ENGINE, before, after);
    }

    @Test
    void acceptsBothFormsAndPreservesValidManualWrapping() {
        String compact = """
            /**
             * @param p two words
             */
            class T {}
            """;
        String expanded = compact.replace("@param p two words", "@param p\n *     two\n *     words");
        assertThat(ENGINE.check(Texts.model(compact))).isEmpty();
        assertThat(ENGINE.repair(Texts.model(expanded)).changed()).isFalse();
        assertRepair(engine(120, JavadocBlockTagLayout.COMPACT), expanded, compact);
        assertRepair(
            engine(120, JavadocBlockTagLayout.EXPANDED),
            compact,
            compact.replace("@param p two words", "@param p\n *     two words")
        );
    }

    @Test
    void keepsTheWholeReferenceWithSeeAndTheFirstArgumentWithSince() {
        String before = """
            /**
             * @see String#replace(char, char) a label
             * @since 1.0 first version
             */
            class T {}
            """;
        String after = """
            /**
             * @see String#replace(char, char)
             *     a label
             *
             * @since 1.0
             *     first version
             */
            class T {}
            """;
        assertRepair(engine(120, JavadocBlockTagLayout.EXPANDED), before, after);
    }

    @Test
    void treatsAQuotedPreTagAsInlineCodeAndStillFormatsTheBlockTags() {
        String before = """
            /**
             * Writes a literal {@code <pre>} marker.
             *
             * @return a literal marker
             *                  for documentation
             */
            class T {}
            """;
        String after = before.replace(
            "@return a literal marker\n *                  for documentation",
            "@return\n *     a literal marker for documentation"
        );
        assertRepair(ENGINE, before, after);
    }

    @Test
    void preservesStructuredDescriptionsAndMarkdown() {
        String structured = """
            /**
             * @return first line
             * <pre>
             *   code with       spacing
             * </pre>
             */
            class T {}
            """;
        String markdown = "/// @return a value\n///         with more text\nclass T {}\n";
        String protectedComment = (
            "// @formatter:off\n/**\n * @return some\n *           text\n */\nclass T {}\n// @formatter:on\n"
        );

        assertThat(ENGINE.repair(Texts.model(structured)).changed()).isFalse();
        assertThat(ENGINE.repair(Texts.model(markdown)).changed()).isFalse();
        assertThat(ENGINE.repair(Texts.model(protectedComment)).changed()).isFalse();
    }

    @Test
    void refusesTagEditsForInconsistentCompilerPositions() {
        String before = """
            /**
             * Describes the result.
             *
             * @return the observed value
             */
            class T {}
            """.replace("\n", "\r\n");
        var model = Texts.model(before);
        var layout = new Layout(
            model, Texts.BASE.toBuilder().javadocBlockTagLayout(JavadocBlockTagLayout.EXPANDED).build()
        );
        var positions = model.docTrees().getSourcePositions();
        String after = before.replace("@return the observed value", "@return\r\n *     the observed value");
        assertRepair(engine(120, JavadocBlockTagLayout.EXPANDED), before, after);
        assertThat(JavadocBlockTags.check(layout)).hasSize(1);

        int start = before.indexOf("@return");
        int end = before.indexOf("\r\n", start);
        int afterComment = before.indexOf("*/") + 3;
        for (var report : List.of(
            TagOffsets.both("start before the comment", positions, -1, end),
            TagOffsets.both("nonpositive tag length", positions, start, start),
            TagOffsets.both("end beyond the comment", positions, start, afterComment),
            TagOffsets.both("end inside the CRLF delimiter", positions, start, end + 1)
        )) {
            assertThat(JavadocBlockTags.check(layout, report)).as(report.description()).isEmpty();
        }
    }

    @Test
    void refusesInvalidTypeParameterNameEnds() {
        String before = """
            /**
             * @param <T> \t documented type
             */
            class T<T> {}
            """;
        var model = Texts.model(before);
        var layout = new Layout(
            model, Texts.BASE.toBuilder().javadocBlockTagLayout(JavadocBlockTagLayout.EXPANDED).build()
        );
        var positions = model.docTrees().getSourcePositions();
        String after = before.replace("@param <T> \t documented type", "@param <T>\n *     documented type");
        assertRepair(engine(120, JavadocBlockTagLayout.EXPANDED), before, after);

        for (int end : List.of(-1, before.indexOf("*/") + 2, before.indexOf(" \t"), before.indexOf("\t"))) {
            var offsets = new TagOffsets(
                "type parameter name end at " + end,
                positions,
                DocTree.Kind.IDENTIFIER,
                OptionalInt.empty(),
                OptionalInt.of(end)
            );
            assertThat(JavadocBlockTags.check(layout, offsets)).as(offsets.description()).isEmpty();
        }
    }

    @Test
    void refusesInvalidSinceBodyStarts() {
        String before = """
            /**
             * @since 1.2 this release
             */
            class T {}
            """;
        var model = Texts.model(before);
        var layout = new Layout(
            model, Texts.BASE.toBuilder().javadocBlockTagLayout(JavadocBlockTagLayout.EXPANDED).build()
        );
        var positions = model.docTrees().getSourcePositions();
        String after = before.replace("@since 1.2 this release", "@since 1.2\n *     this release");
        assertRepair(engine(120, JavadocBlockTagLayout.EXPANDED), before, after);

        for (int start : List.of(-1, before.indexOf("*/") + 2)) {
            var offsets = new TagOffsets(
                "since body start at " + start, positions, DocTree.Kind.TEXT, OptionalInt.of(start), OptionalInt.empty()
            );
            assertThat(JavadocBlockTags.check(layout, offsets)).as(offsets.description()).isEmpty();
        }
    }

    private record TagOffsets(
        String description, DocSourcePositions delegate, DocTree.Kind kind, OptionalInt start, OptionalInt end
    ) implements DocSourcePositions {

        static TagOffsets both(String description, DocSourcePositions delegate, int start, int end) {
            return new TagOffsets(
                description, delegate, DocTree.Kind.RETURN, OptionalInt.of(start), OptionalInt.of(end)
            );
        }

        @Override
        public long getStartPosition(CompilationUnitTree unit, DocCommentTree comment, DocTree node) {
            return (
                node.getKind() == kind && start.isPresent()
                ? start.getAsInt() : delegate.getStartPosition(unit, comment, node)
            );
        }

        @Override
        public long getEndPosition(CompilationUnitTree unit, DocCommentTree comment, DocTree node) {
            return (
                node.getKind() == kind && end.isPresent()
                ? end.getAsInt() : delegate.getEndPosition(unit, comment, node)
            );
        }

        @Override
        public long getStartPosition(CompilationUnitTree unit, Tree node) {
            return delegate.getStartPosition(unit, node);
        }

        @Override
        public long getEndPosition(CompilationUnitTree unit, Tree node) {
            return delegate.getEndPosition(unit, node);
        }
    }

    private static Engine engine(int limit, JavadocBlockTagLayout style) {
        return new Engine(
            Texts.BASE.toBuilder().javadocTags(false).maxLineLength(limit).javadocBlockTagLayout(style).build(),
            Javadoc.rules()
        );
    }

    private static void assertRepair(Engine engine, String before, String after) {
        var repaired = engine.repair(Texts.model(before));
        assertThat(repaired.model().text()).isEqualTo(after);
        assertThat(repaired.remaining()).isEmpty();
        assertThat(engine.repair(repaired.model()).changed()).isFalse();
    }
}
