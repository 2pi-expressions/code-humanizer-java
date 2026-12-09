// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

package com.twopiexpressions.humanizer.java.annotations;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AnnotationContractTest {
    @ParameterizedTest
    @ValueSource(classes = { DoNotImportNestedTypes.class, DoNotImportNestedType.class })
    void hasClassRetentionAndDocumentation(Class<?> annotation) {
        assertThat(annotation.isAnnotation()).isTrue();
        assertThat(annotation.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.CLASS);
        assertThat(annotation.isAnnotationPresent(Documented.class)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(classes = { DoNotImportNestedTypes.class, DoNotImportNestedType.class })
    void hasClassRetentionAndTypeTarget(Class<?> annotation) {
        assertThat(annotation.getAnnotation(Target.class).value()).containsExactly(ElementType.TYPE);
    }

    @ParameterizedTest
    @ValueSource(classes = PackageAccess.class)
    void packageAccessTargetsDeclarationsThatCanUsePackageAccess(Class<?> annotation) {
        assertThat(annotation.getAnnotation(Target.class).value()).containsExactlyInAnyOrder(
            ElementType.TYPE,
            ElementType.ANNOTATION_TYPE,
            ElementType.CONSTRUCTOR,
            ElementType.METHOD,
            ElementType.FIELD
        );
    }

    @Test
    void packageAccessRequiresAnExplicitReason() throws NoSuchMethodException {
        assertThat(PackageAccess.class.getDeclaredMethod("reason").getDefaultValue()).isNull();
    }

    @Test
    void packageAccessDocumentsSourceVisibility() {
        assertThat(PackageAccess.class.getAnnotation(Retention.class).value()).isEqualTo(RetentionPolicy.SOURCE);
        assertThat(PackageAccess.class.isAnnotationPresent(Documented.class)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(classes = { DoNotImportNestedTypes.class, DoNotImportNestedType.class, PackageAccess.class })
    void isJava8Bytecode(Class<?> annotation) throws IOException {
        assertThat(classFileMajorVersion(annotation)).isEqualTo(52);
    }

    private static int classFileMajorVersion(Class<?> type) throws IOException {
        try (
            InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class");
            DataInputStream data = new DataInputStream(in)
        ) {
            assertThat(data.readInt()).isEqualTo(0xCAFEBABE);
            data.readUnsignedShort();
            return data.readUnsignedShort();
        }
    }
}
