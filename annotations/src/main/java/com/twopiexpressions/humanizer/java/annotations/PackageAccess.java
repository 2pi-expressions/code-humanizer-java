// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0
package com.twopiexpressions.humanizer.java.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * States that a declaration deliberately uses Java package access rather than accidentally omitting an access
 * modifier.
 *
 * <p>Apply this annotation only to a declaration that has no {@code public}, {@code protected}, or {@code private}
 * modifier. Source-analysis tools can require the annotation for every package-access declaration, making that
 * visibility choice explicit without relying on a specially worded comment. The marker and its rationale belong
 * to the source declaration. Compiled code expresses its visibility through the ordinary Java access flags.</p>
 */
@Documented
@Retention(RetentionPolicy.SOURCE)
@Target({
    ElementType.TYPE,
    ElementType.ANNOTATION_TYPE,
    ElementType.CONSTRUCTOR,
    ElementType.METHOD,
    ElementType.FIELD,
})
public @interface PackageAccess {
    /**
     * Explains which package peers require access and why {@code private} would be too narrow. For a member or
     * nested type, the rationale also explains why outside-package subclasses must not receive {@code protected}
     * access. Public API exposure is a separate design decision and is never the default alternative.
     *
     * @return non-empty visibility rationale
     */
    String reason();
}
