// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

plugins {
    java
}

// The harness source set holds the conformance components; the engine's main code never depends on it.
val harness = sourceSets.create("harness") {
    compileClasspath += sourceSets["main"].output
    runtimeClasspath += sourceSets["main"].output
}

dependencies {
    "harnessImplementation"(project(":conformance"))
    testImplementation(harness.output)
    testImplementation(project(":conformance"))
    testImplementation(project(":twopi-humanizer-java-annotations"))
}

// The engine's code targets Java 17. The harness and the tests use :conformance, which targets Java 25.
tasks.named<JavaCompile>("compileJava") {
    options.release = 17
}
tasks.named<JavaCompile>("compileHarnessJava") {
    options.release = 25
}
tasks.named<JavaCompile>("compileTestJava") {
    options.release = 25
}

tasks.test {
    systemProperty("humanizer.repoRoot", rootDir.path)
    inputs.dir("src/test/fixtures").withPropertyName("syntaxFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("samples/input/structured-source-boundaries"))
        .withPropertyName("structuredSourceFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rootProject.file("samples/input/escaped-signed-literals/EscapedSignedLiterals.java"))
        .withPropertyName("escapedSignedLiterals").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("samples/input/annotated-dimension-ownership"))
        .withPropertyName("dimensionAndReferenceFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("samples/input/ignorable-identifier-characters"))
        .withPropertyName("identifierSpellingFixture").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("samples/input/documentation-lexical-boundaries"))
        .withPropertyName("recordComponentFixture").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootProject.file("samples/input/source-grammar-branch-witnesses"))
        .withPropertyName("constructorGrammarFixture").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(rootProject.file("samples/input/qualified-module-directives/module-info.java"))
        .withPropertyName("qualifiedModuleFixture").withPathSensitivity(PathSensitivity.RELATIVE)
    maxHeapSize = "2g"
}

// Runs over the conformance corpus; not part of 'build' or 'check'.
for (tier in listOf("core", "small", "extended")) {
    val suffix = tier.replaceFirstChar(Char::titlecase)
    tasks.register<JavaExec>("syntax$suffix") {
        group = "conformance"
        description = "Runs the gap layer's components over the $tier conformance corpus."
        dependsOn(":conformance:corpus$suffix")
        javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
        classpath = harness.runtimeClasspath
        mainClass = "com.twopiexpressions.humanizer.java.conformance.run.ConformanceMain"
        maxHeapSize = "4g"
        args(
            "--repo", rootDir.path,
            "--corpus", rootDir.resolve("conformance/build/corpus").path,
            "--out", layout.buildDirectory.get().asFile.path,
            "--tier", tier,
            "--transform", "gap-roundtrip",
            "--transform", "gap-braces",
            "--checker", "multiline-body-braces"
        )
    }
}

tasks.register("syntaxClasspath") {
    description = "Prints the harness runtime class path, for measuring runs outside Gradle."
    val runtime = harness.runtimeClasspath
    doLast {
        println(runtime.asPath)
    }
}
