// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

plugins {
    `java-library`
}

// This module is both part of the complete Code Humanizer build and an independently includable composite build.
// The latter lets consumers compile against policy annotations without publishing an interim local artifact.
if (project == rootProject) {
    group = "com.2pi-expressions.humanizer"
    version = providers.gradleProperty("twopi.humanizerAnnotationsVersion").getOrElse("0.0.0-local")

    java {
        toolchain.languageVersion = JavaLanguageVersion.of(25)
        withSourcesJar()
        withJavadocJar()
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release = 8
        options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options"))
    }

    dependencies {
        testImplementation(platform("org.junit:junit-bom:6.1.3"))
        testImplementation("org.junit.jupiter:junit-jupiter")
        testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}
