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

configurations["harnessImplementation"].extendsFrom(configurations["implementation"])

dependencies {
    implementation(project(":syntax"))
    "harnessImplementation"(project(":conformance"))
    testImplementation(harness.output)
    testImplementation(project(":conformance"))
    testImplementation(project(":twopi-humanizer-java-annotations"))
}

// The engine targets Java 17. The harness and the tests use :conformance, which targets Java 25.
tasks.named<JavaCompile>("compileJava") {
    options.release = 17
}
tasks.named<JavaCompile>("compileHarnessJava") {
    options.release = 25
}
tasks.named<JavaCompile>("compileTestJava") {
    options.release = 25
}

val proseCorpus = rootDir.resolve("docs/specs/string-reflow")
tasks.register<JavaExec>("trainStringReflow") {
    group = "verification"
    description = "Fits the string reflow classifier and reports the held-out corpus results."
    dependsOn(tasks.testClasses)
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "com.twopiexpressions.humanizer.java.engine.rules.ProseTraining"
    val output = layout.buildDirectory.dir("string-reflow")
    inputs.dir(proseCorpus).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(output)
    args(proseCorpus.path, output.get().asFile.path)
}

tasks.test {
    systemProperty("humanizer.repoRoot", rootDir.path)
    inputs.dir(proseCorpus).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootDir.resolve("samples/input/string-reflow-composed")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(rootDir.resolve("samples/expected/string-reflow-composed")).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("src/test/fixtures/rule-order").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(
        rootDir.resolve("samples/input/documented-members/Delivery.java"),
        rootDir.resolve("samples/input/key-value-multiline-comments/CommentBetweenPairs.java"),
        rootDir.resolve("samples/expected/key-value-multiline-comments/CommentBetweenPairs.java"),
        rootDir.resolve("samples/input/line-floor-boundaries/DocumentationFloors.java"),
        rootDir.resolve("samples/input/mixed-loop-arrays/LoopArrays.java"),
        rootDir.resolve("samples/expected/mixed-loop-arrays/LoopArrays.java"),
        rootDir.resolve("samples/input/escaped-line-statements/TranslatedLines.java"),
        rootDir.resolve("samples/expected/escaped-line-statements/TranslatedLines.java"),
        rootDir.resolve("samples/input/deep-width-candidates/WidthCascade.java"),
        rootDir.resolve("samples/expected/deep-width-candidates/WidthCascade.java")
    )
    maxHeapSize = "2g"
}

// Runs over the conformance corpus; not part of 'build' or 'check'.
tasks.register<JavaExec>("engineLocalCorpus") {
    group = "conformance"
    description = "Runs read-only repair invariants over the developer's optional local Java projects."
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    classpath = harness.runtimeClasspath
    mainClass = "com.twopiexpressions.humanizer.java.engine.harness.LocalCorpus"
    maxHeapSize = "2g"
    val list = rootProject.layout.projectDirectory.file("local-java-projects.txt")
    val report = layout.buildDirectory.file("reports/conformance/local-corpus.md")
    args(list.asFile.path, report.get().asFile.path)
    doFirst {
        report.get().asFile.delete()
        require(list.asFile.isFile) { "Create local-java-projects.txt as described in docs/harness-guide.md." }
    }
}

for (tier in listOf("core", "small", "extended")) {
    val suffix = tier.replaceFirstChar(Char::titlecase)
    tasks.register<JavaExec>("engine$suffix") {
        group = "conformance"
        description = "Runs the engine over the $tier conformance corpus."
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
            "--transform", "humanizer-repair",
            "--checker", "humanizer"
        )
    }
}

// The stress runs of the evaluation harness; not part of 'build' or 'check'.
for (tier in listOf("core", "small", "extended")) {
    val suffix = tier.replaceFirstChar(Char::titlecase)
    for ((name, options) in listOf(
        "Stress" to listOf("--max", "40", "--max", "20", "--max", "4"),
        "Flattened" to listOf("--flatten"),
        "Created" to emptyList()
    )) {
        tasks.register<JavaExec>("engine$name$suffix") {
            group = "conformance"
            description = "Runs the engine's '$name' stress run over the $tier conformance corpus."
            dependsOn(":conformance:corpus$suffix")
            javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
            classpath = harness.runtimeClasspath
            mainClass = "com.twopiexpressions.humanizer.java.engine.harness.StressMain"
            maxHeapSize = "8g"
            args(
                listOf(
                    "--repo", rootDir.path,
                    "--corpus", rootDir.resolve("conformance/build/corpus").path,
                    "--out", layout.buildDirectory.get().asFile.path,
                    "--tier", tier
                ) + options
            )
        }
    }
}

tasks.register("engineClasspath") {
    description = "Prints the harness runtime class path, for measuring runs outside Gradle."
    val runtime = harness.runtimeClasspath
    doLast {
        println(runtime.asPath)
    }
}

for ((name, file) in mapOf("Layout" to "layout", "Documentation" to "documentation")) {
    tasks.register<JavaExec>("engine${name}Small") {
        group = "conformance"
        description = "Checks the Small corpus under the $file stress settings."
        dependsOn(":conformance:corpusSmall")
        javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
        classpath = harness.runtimeClasspath
        mainClass = "com.twopiexpressions.humanizer.java.engine.harness.StressMain"
        maxHeapSize = "4g"
        val settings = layout.projectDirectory.file("src/harness/settings/$file.properties")
        inputs.file(settings).withPathSensitivity(PathSensitivity.RELATIVE)
        args(
            "--repo", rootDir.path,
            "--corpus", rootDir.resolve("conformance/build/corpus").path,
            "--out", layout.buildDirectory.get().asFile.path,
            "--tier", "small",
            "--settings", settings.asFile.path
        )
    }
}

@Suppress("UNCHECKED_CAST")
val narrowExtendedSources = rootProject.extra["humanizerNarrowExtendedSources"] as List<String>
tasks.register<JavaExec>("engineNarrowExtended") {
    group = "conformance"
    description = "Checks selected Extended sources at a fixed width of 44 columns under the documentation profile."
    dependsOn(":conformance:corpusExtended")
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    classpath = harness.runtimeClasspath
    mainClass = "com.twopiexpressions.humanizer.java.engine.harness.StressMain"
    maxHeapSize = "4g"
    val settings = layout.projectDirectory.file("src/harness/settings/documentation.properties")
    inputs.file(settings).withPathSensitivity(PathSensitivity.RELATIVE)
    args(
        "--repo", rootDir.path,
        "--corpus", rootDir.resolve("conformance/build/corpus").path,
        "--out", layout.buildDirectory.get().asFile.path,
        "--tier", "extended",
        "--max", "44",
        "--settings", settings.asFile.path
    )
    args(narrowExtendedSources.flatMap { listOf("--only", it) })
}

for ((name, profile, selection) in listOf(
    Triple("DirectedFixtures", "layout", emptyList()),
    Triple("IsolatedFixtureWidths", "documentation", listOf("--rules", "line-length"))
)) {
    tasks.register<JavaExec>("engine$name") {
        group = "conformance"
        description = "Checks curated Java examples at 38 and 72 columns under the $profile profile."
        javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
        classpath = harness.runtimeClasspath
        mainClass = "com.twopiexpressions.humanizer.java.engine.harness.StressMain"
        maxHeapSize = "2g"
        val manifest = rootDir.resolve("conformance/directed-fixtures.txt")
        val settings = layout.projectDirectory.file("src/harness/settings/$profile.properties")
        inputs.files(manifest, settings).withPathSensitivity(PathSensitivity.RELATIVE)
        inputs.dir(rootDir.resolve("samples/input")).withPathSensitivity(PathSensitivity.RELATIVE)
        args(
            "--repo", rootDir.path,
            "--corpus", rootDir.resolve("conformance/build/corpus").path,
            "--out", layout.buildDirectory.get().asFile.path,
            "--manifest", manifest.path,
            "--tier", "small",
            "--max", "38",
            "--max", "72",
            "--settings", settings.asFile.path
        )
        args(selection)
    }
}

apply(from = "isolated-rules.gradle.kts")
