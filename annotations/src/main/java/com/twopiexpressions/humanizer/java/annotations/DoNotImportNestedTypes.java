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
 * Requires member types of the annotated type to be referenced through their containing type rather than imported
 * directly.
 *
 * <p>The annotation is retained in class files so source tools can enforce the policy for compiled dependencies.
 * It has no runtime effect.</p>
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface DoNotImportNestedTypes {
}
