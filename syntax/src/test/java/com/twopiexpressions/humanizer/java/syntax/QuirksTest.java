// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.syntax;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Each known javac quirk has a fixture, which reads without a defect and uses the quirk's alternative.
 */
class QuirksTest {

    private static final Path FIXTURES = Path.of("src/test/fixtures/quirks");

    private static final Map<String, String> QUIRKS = new TreeMap<>(Map.ofEntries(
        Map.entry("EnumConstant.java", "enum constant"),
        Map.entry("BracketsAfterName.java", "brackets after a name"),
        Map.entry("AnnotatedBracketsAfterName.java", "brackets after a name"),
        Map.entry("BracketsAfterLaterName.java", "brackets after a later variable's name"),
        Map.entry("SeveralVariables.java", "several variables"),
        Map.entry("FurtherEmptyDimension.java", "further empty dimension"),
        Map.entry("VarargsAnnotation.java", "type annotation on varargs"),
        Map.entry("AnnotationAfterTypeParameters.java", "annotation after type parameters"),
        Map.entry("ExplicitTypeArguments.java", "explicit type arguments of a call"),
        Map.entry("ResourceVariable.java", "existing variable as a resource"),
        Map.entry("AnnotationType.java", "@interface"),
        Map.entry("IntersectionCast.java", "intersection cast"),
        Map.entry("QualifiedTypeAnnotation.java", "type annotation in a qualified type")
    ));

    @Test
    void eachFixtureUsesItsQuirk() throws IOException {
        for (Map.Entry<String, String> entry : QUIRKS.entrySet()) {
            SourceModel model = Models.read(Files.readAllBytes(FIXTURES.resolve(entry.getKey())), entry.getKey());

            assertThat(model.quirkUses()).as(entry.getKey()).containsKey(entry.getValue());
        }
    }

    @Test
    void everyFixtureIsListed() throws IOException {
        try (var files = Files.list(FIXTURES)) {
            assertThat(files.map(path -> path.getFileName().toString()).sorted()).containsExactlyElementsOf(
                QUIRKS.keySet()
            );
        }
    }
}
