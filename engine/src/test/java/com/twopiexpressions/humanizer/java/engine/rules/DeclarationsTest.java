// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.engine.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.twopiexpressions.humanizer.java.engine.Configuration;
import com.twopiexpressions.humanizer.java.engine.Engine;
import com.twopiexpressions.humanizer.java.engine.Finding;
import com.twopiexpressions.humanizer.java.engine.Texts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeclarationsTest {

    private static final Engine ENGINE = new Engine(Texts.BASE, Declarations.rules());

    @Test
    void ordersModifiersAndKeepsTheirWhitespace() {
        String text = "class T {\n    final static public  int A = 1;\n    synchronized public void m() {\n    }\n}\n";

        assertThat(rules(text)).containsExactly(Declarations.MODIFIER_ORDER, Declarations.MODIFIER_ORDER);
        assertThat(repair(text)).isEqualTo(
            "class T {\n    public static final  int A = 1;\n    public synchronized void m() {\n    }\n}\n"
        );
    }

    @Test
    void neverMovesAModifierPastAnAnnotation() {
        String text = (
            "class T {\n" +
            "    static @Deprecated public int a;\n" +
            "    public static @Nullable String name() {\n" +
            "        return null;\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(rules(text)).isEmpty();
    }

    @Test
    void reportsButDoesNotRepairARunThatHoldsAComment() {
        String text = "class T {\n    static /* shared */ public int a;\n}\n";

        List<Finding> findings = ENGINE.check(Texts.model(text));

        assertThat(findings).extracting(Finding::rule, Finding::repairable)
        .containsExactly(org.assertj.core.api.Assertions.tuple(Declarations.MODIFIER_ORDER, false));
    }

    @Test
    void ordersTheModifiersOfARequiresDirective() {
        String text = "module m {\n    requires static transitive a;\n}\n";

        assertThat(
            new Engine(Texts.BASE, Declarations.rules()).repair(Texts.model(text, "module-info.java")).model().text()
        )
        .isEqualTo("module m {\n    requires transitive static a;\n}\n");
    }

    @Test
    void reportsEachFurtherVariableOfADeclaration() {
        String text = (
            "class T {\n" +
            "    int a, b;\n" +
            "    void m() {\n" +
            "        int c = 1, d[] = {}, e;\n" +
            "        for (int i = 0, n = 2; i < n; i++) {\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );

        List<Finding> findings = (
            ENGINE.check(Texts.model(text)).stream()
            .filter(finding -> finding.rule().equals(Declarations.SINGLE_DECLARATION)).toList()
        );

        assertThat(findings).extracting(Finding::line, Finding::column).containsExactly(
            org.assertj.core.api.Assertions.tuple(2, 12),
            org.assertj.core.api.Assertions.tuple(4, 20),
            org.assertj.core.api.Assertions.tuple(4, 30),
            org.assertj.core.api.Assertions.tuple(5, 25)
        );
    }

    @Test
    void acceptsParametersAndSeparateDeclarations() {
        String text = "class T {\n    int a;\n    int b;\n    void m(int c, int d) {\n    }\n}\n";

        assertThat(rules(text)).isEmpty();
    }

    @Test
    void reportsATopLevelTypeNotNamedAfterItsFile() {
        String text = "class T {\n}\nclass Other {\n}\nrecord Point(int x) {\n}\n";

        List<Finding> findings = ENGINE.check(Texts.model(text));

        assertThat(findings).extracting(Finding::rule, Finding::line).containsExactly(
            org.assertj.core.api.Assertions.tuple(Declarations.TYPE_NAME, 3),
            org.assertj.core.api.Assertions.tuple(Declarations.TYPE_NAME, 5)
        );
    }

    @Test
    void reportsStarImports() {
        String text = "import static java.util.Map.*;\n\nimport java.util.*;\nimport java.util.List;\nclass T {\n}\n";

        assertThat(ENGINE.check(Texts.model(text))).extracting(Finding::rule, Finding::line).containsExactly(
            org.assertj.core.api.Assertions.tuple(Declarations.STAR_IMPORT, 1),
            org.assertj.core.api.Assertions.tuple(Declarations.STAR_IMPORT, 3),
            org.assertj.core.api.Assertions.tuple(Declarations.IMPORT_SEPARATION, 5)
        );
        assertThat(rules(text)).doesNotContain(Declarations.IMPORT_ORDER);
    }

    @Test
    void givesAnAnnotationSpreadAcrossLinesItsFirstAndLastLines() {
        String text = (
            "class T {\n" +
            "    @B @A(\n" +
            "        x = 1\n" +
            "    ) int value;\n" +
            "    @C(\n" +
            "        y = 2\n" +
            "    ) // why\n" +
            "    int other;\n" +
            "}\n"
        );

        assertThat(repair(text)).isEqualTo(
            (
                "class T {\n" +
                "    @B\n" +
                "    @A(\n" +
                "        x = 1\n" +
                "    )\n" +
                "    int value;\n" +
                "    @C(\n" +
                "        y = 2\n" +
                "    ) // why\n" +
                "    int other;\n" +
                "}\n"
            )
        );
    }

    @Test
    void leavesAnAnnotationThatIsTheValueOfAnotherAlone() {
        String text = "class T {\n    @A(b = @B(\n        c = 1\n    ))\n    int value;\n}\n";

        assertThat(rules(text)).doesNotContain(Declarations.ANNOTATION_LINE);
    }

    @Test
    void splitsDeclarationsWhenConfigured() {
        String text = (
            "class T {\n" +
            "    private static int a = 1, b[] = {};\n" +
            "    void m() {\n" +
            "        long c, // first\n" +
            "            d; // second\n" +
            "        int e, f; // both or the last?\n" +
            "        for (int i = 0, n = 2; i < n; i++) {\n" +
            "        }\n" +
            "    }\n" +
            "}\n"
        );
        Engine split = new Engine(Texts.BASE.withSplitDeclarations(true), Declarations.rules());

        assertThat(split.repair(Texts.model(text)).model().text()).isEqualTo(
            (
                "class T {\n" +
                "    private static int a = 1;\n" +
                "    private static int[] b = {};\n" +
                "    void m() {\n" +
                "        long c; // first\n" +
                "            long d; // second\n" +
                "        int e, f; // both or the last?\n" +
                "        for (int i = 0, n = 2; i < n; i++) {\n" +
                "        }\n" +
                "    }\n" +
                "}\n"
            )
        );
        assertThat(split.check(Texts.model(text))).filteredOn(Finding::repairable)
        .filteredOn(finding -> finding.rule().equals(Declarations.SINGLE_DECLARATION)).hasSize(2);
    }

    @Test
    void givesEachVariableOfADocumentedGroupACopyOfItsDocumentation() {
        String text = (
            "class T {\n" +
            "    /**\n" +
            "     * Both limits.\n" +
            "     */\n" +
            "    public static final int FIRST = 1, SECOND = 2;\n" +
            "    /// Both marks,\n" +
            "    /// low and high.\n" +
            "    public int low,\n" +
            "        high;\n" +
            "    /** Mixed dimensions, documented together. */\n" +
            "    public int[] counts, totals[];\n" +
            "    // An ordinary comment documents nothing.\n" +
            "    int plain, other;\n" +
            "}\n"
        );
        Engine split = new Engine(Texts.BASE.withSplitDeclarations(true), Declarations.rules());

        assertThat(split.check(Texts.model(text)))
        .filteredOn(finding -> finding.rule().equals(Declarations.SINGLE_DECLARATION))
        .extracting(Finding::line, Finding::repairable)
        .containsExactly(tuple(5, true), tuple(9, true), tuple(11, true), tuple(13, true));

        assertThat(split.repair(Texts.model(text)).model().text()).isEqualTo(
            (
                "class T {\n" +
                "    /**\n" +
                "     * Both limits.\n" +
                "     */\n" +
                "    public static final int FIRST = 1;\n" +
                "    /**\n" +
                "     * Both limits.\n" +
                "     */\n" +
                "    public static final int SECOND = 2;\n" +
                "    /// Both marks,\n" +
                "    /// low and high.\n" +
                "    public int low;\n" +
                "        /// Both marks,\n" +
                "        /// low and high.\n" +
                "        public int high;\n" +
                "    /** Mixed dimensions, documented together. */\n" +
                "    public int[] counts;\n" +
                "    /** Mixed dimensions, documented together. */\n" +
                "    public int[][] totals;\n" +
                "    // An ordinary comment documents nothing.\n" +
                "    int plain;\n" +
                "    int other;\n" +
                "}\n"
            )
        );
    }

    @Test
    void movesArrayBracketsToTheType() {
        String text = "class T {\n    int a[], b[];\n    String[] c[];\n    void m(String args[]) {\n    }\n}\n";

        assertThat(repair(text)).isEqualTo(
            "class T {\n    int[] a, b;\n    String[][] c;\n    void m(String[] args) {\n    }\n}\n"
        );
    }

    @Test
    void preservesTheArrayLevelOfAnnotationsWhenBracketsFollowTheName() {
        String text = """
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;

            class T {
                @Target(ElementType.TYPE_USE)
                @interface Dimension {
                }

                String @Dimension [] annotatedType[];
                String annotatedDeclarator[] @Dimension [];
            }
            """;
        Engine engine = new Engine(Texts.BASE, Declarations.rules());

        assertThat(engine.repair(Texts.model(text)).model().text()).isEqualTo(text);
        assertThat(engine.check(Texts.model(text)).stream().filter(finding -> finding.rule().equals(
            Declarations.ARRAY_TYPE_STYLE
        ))).hasSize(2).noneMatch(Finding::repairable);
    }

    @Test
    void splitsADeclarationOfMixedDimensionsUnlessAllowed() {
        String text = "class T {\n    String[] a, b[];\n}\n";

        assertThat(repair(text)).isEqualTo("class T {\n    String[] a;\n    String[][] b;\n}\n");

        assertThat(
            new Engine(Texts.BASE.toBuilder().mixedArrayDeclarations(true).build(), Declarations.rules()).check(
                Texts.model(text)
            )
        )
        .extracting(Finding::rule).doesNotContain(Declarations.ARRAY_TYPE_STYLE);
    }

    @Test
    void repairsCommonDimensionsInForInitializersAndPreservesMixedDimensions() throws IOException {
        Path samples = Path.of(System.getProperty("humanizer.repoRoot")).resolve("samples");
        Path example = Path.of("mixed-loop-arrays/LoopArrays.java");
        var model = Texts.model(Files.readString(samples.resolve("input").resolve(example)), "LoopArrays.java");
        String expected = Files.readString(samples.resolve("expected").resolve(example));

        assertThat(ENGINE.check(model)).filteredOn(finding -> finding.rule().equals(Declarations.ARRAY_TYPE_STYLE))
        .extracting(Finding::repairable).containsExactly(true, false, true);

        assertThat(ENGINE.repair(model).model().text()).isEqualTo(expected);
    }

    @Test
    void ordersImportsAsGoogleStyleDoes() {
        String text = (
            "import java.util.Map;\nimport static java.util.Objects.requireNonNull;\n\nimport java.util.List;\n"
            + "import static java.util.Collections.emptyList;\nclass T {\n}\n"
        );

        assertThat(repair(text)).isEqualTo(
            "import static java.util.Collections.emptyList;\nimport static java.util.Objects.requireNonNull;\n\n"
            + "import java.util.List;\nimport java.util.Map;\n\nclass T {\n}\n"
        );
    }

    @Test
    void separatesImportsFromTheFirstTypeBeforeItsLeadingComments() {
        String text = (
            "import java.util.UUID; // Used for IDs.\r\n"
            + "// Type overview.\r\n/** A type. */\r\n@Deprecated\r\nclass T {}"
        );
        var result = ENGINE.repair(Texts.model(text));

        assertThat(rules(text)).containsExactly(Declarations.IMPORT_SEPARATION);
        assertThat(result.model().text()).isEqualTo(text.replace("\r\n// Type", "\r\n\r\n// Type"));
        assertThat(result.remaining()).isEmpty();
        assertThat(ENGINE.repair(result.model()).changed()).isFalse();
    }

    @Test
    void separatesAPackedImportFromItsTypeAndKeepsExistingBlankLines() {
        String packed = "import java.util.UUID; class T {}\n";
        assertThat(repair(packed)).isEqualTo("import java.util.UUID;\n\nclass T {}\n");

        String bare = "import java.util.UUID;\r\nclass T {}";
        assertThat(repair(bare)).isEqualTo("import java.util.UUID;\r\n\r\nclass T {}");

        String trailing = "import java.util.UUID; /// Used for IDs.\nclass T {}\n";
        assertThat(repair(trailing)).isEqualTo("import java.util.UUID; /// Used for IDs.\n\nclass T {}\n");

        String separated = "import java.util.UUID;\n\n/** A type. */\nclass T {}\n";
        assertThat(ENGINE.check(Texts.model(separated))).isEmpty();
        assertThat(repair(separated)).isEqualTo(separated);
    }

    @Test
    void leavesAnImportBoundaryInsideAFormatterOffRegionUnchanged() {
        String text = "// @formatter:off\nimport java.util.UUID;\nclass T {}\n// @formatter:on\n";

        assertThat(ENGINE.check(Texts.model(text))).isEmpty();
        assertThat(repair(text)).isEqualTo(text);
    }

    @Test
    void reportsImportsOutOfOrderWithACommentAmongThem() {
        String text = "import java.util.Map;\n// Collections.\nimport java.util.List;\nclass T {\n}\n";

        assertThat(ENGINE.check(Texts.model(text))).filteredOn(
            finding -> finding.rule().equals(Declarations.IMPORT_ORDER)
        )
        .extracting(Finding::repairable).containsExactly(false);
    }

    @Test
    void keepsOverloadsTogetherAndMovesThemOnlyWhenAllowed() {
        String text = (
            "class T {\n" +
            "    void run() {\n" +
            "    }\n" +
            "\n" +
            "    int size;\n" +
            "\n" +
            "    // With a count.\n" +
            "    void run(int count) {\n" +
            "    }\n" +
            "}\n"
        );

        assertThat(ENGINE.check(Texts.model(text))).filteredOn(finding -> finding.rule().equals(Declarations.OVERLOADS))
        .extracting(Finding::line, Finding::repairable).containsExactly(
            org.assertj.core.api.Assertions.tuple(8, false)
        );

        assertThat(
            new Engine(Texts.BASE.toBuilder().reorderOverloads(true).build(), Declarations.rules()).repair(
                Texts.model(text)
            ).model().text()
        )
        .isEqualTo((
            "class T {\n" +
            "    void run() {\n" +
            "    }\n" +
            "\n" +
            "    // With a count.\n" +
            "    void run(int count) {\n" +
            "    }\n" +
            "\n" +
            "    int size;\n" +
            "}\n"
        ));
    }

    private static List<String> rules(String text) {
        return ENGINE.check(Texts.model(text)).stream().map(Finding::rule).toList();
    }

    private static String repair(String text) {
        return ENGINE.repair(Texts.model(text)).model().text();
    }
}
