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
 * Requires the annotated nested type to be referenced through its containing type rather than imported directly.
 *
 * <p>Using this annotation on a top-level type is invalid the 2pi Code Humanizer policy even though Java's annotation
 * target model cannot express the nested-type-only restriction. The annotation is retained in class files for source
 * tools and has no runtime effect.</p>
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface DoNotImportNestedType {
}
