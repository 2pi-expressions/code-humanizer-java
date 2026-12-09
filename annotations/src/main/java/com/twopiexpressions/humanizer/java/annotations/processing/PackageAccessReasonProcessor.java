// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0
package com.twopiexpressions.humanizer.java.annotations.processing;

import com.twopiexpressions.humanizer.java.annotations.PackageAccess;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

/**
 * Fails compilation when a {@link PackageAccess} reason is blank.
 *
 * <p>The annotation's {@code reason} has no default, so the compiler already refuses an application without one.
 * This processor also refuses an empty or whitespace-only reason. Put the annotations artifact on the annotation
 * processor path to run it; Maven's compiler finds it on the class path. Whether a reason is true and specific
 * remains a matter for review.</p>
 *
 * <p>The processor claims {@link PackageAccess} only. Once any processor runs, javac's {@code -Xlint:processing}
 * warns about every other annotation that no processor claims, so a build that compiles with {@code -Xlint:all} and
 * {@code -Werror} also passes {@code -Xlint:-processing}.</p>
 */
@SupportedAnnotationTypes("com.twopiexpressions.humanizer.java.annotations.PackageAccess")
public final class PackageAccessReasonProcessor extends AbstractProcessor {
    /**
     * Creates the processor; the compiler finds it through its service registration.
     */
    public PackageAccessReasonProcessor() {
        super();
    }

    /**
     * Accepts every source version, because the check reads only annotation values.
     *
     * @return the latest source version the running compiler supports
     */
    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    /**
     * Reports every {@link PackageAccess} application in the round whose reason is blank.
     *
     * @param annotations annotation types present in the round, which can only be {@link PackageAccess}
     * @param round the round's elements
     *
     * @return {@code true}, claiming {@link PackageAccess}, which no other processor needs
     */
    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment round) {
        for (final TypeElement packageAccess : annotations) {
            for (final Element element : round.getElementsAnnotatedWith(packageAccess)) {
                for (final AnnotationMirror mirror : element.getAnnotationMirrors()) {
                    if (mirror.getAnnotationType().asElement().equals(packageAccess)) {
                        check(element, mirror);
                    }
                }
            }
        }
        return true;
    }

    /**
     * Reports one application whose reason is blank.
     *
     * @param element the annotated declaration
     * @param mirror the application of {@link PackageAccess} on it
     */
    private void check(final Element element, final AnnotationMirror mirror) {
        // The annotation's only element is its text reason, which the compiler requires.
        for (final AnnotationValue reason : mirror.getElementValues().values()) {
            if (isBlank(String.valueOf(reason.getValue()))) {
                processingEnv.getMessager().printMessage(
                    Diagnostic.Kind.ERROR,

                    "@PackageAccess reason is blank: name the package peers that need this access and why private"
                    + " would be too narrow",

                    element,
                    mirror,
                    reason
                );
            }
        }
    }

    /**
     * Tests whether text holds nothing but whitespace, as {@code String.isBlank} does on newer Java releases.
     *
     * @param text the reason
     *
     * @return whether the text is empty or whitespace only
     */
    private static boolean isBlank(final String text) {
        int index = 0;
        while (index < text.length()) {
            final int codePoint = text.codePointAt(index);
            if (!Character.isWhitespace(codePoint)) {
                return false;
            }
            index += Character.charCount(codePoint);
        }
        return true;
    }
}
