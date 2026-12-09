// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

import java.net.URI
import java.security.MessageDigest
import java.util.HexFormat

plugins {
    java
}

dependencies {
}

// The harness parses Java 25 with the javac of the JDK it runs on, so all of its code targets Java 25.
tasks.withType<JavaCompile>().configureEach {
    options.release = 25
}
tasks.named<JavaCompile>("compileTestJava") {
    options.release = 25
}

tasks.test {
    systemProperty("humanizer.repoRoot", rootDir.path)
    inputs.files("corpus.txt", "rule-map.txt", "triage.txt")
        .withPropertyName("conformanceConfiguration")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("src/corpus").withPropertyName("featureCorpus").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(rootProject.extra["humanizerSelfCorpusSourceSets"])
        .withPropertyName("selfCorpusSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    maxHeapSize = "1g"
}

// Corpus: each 'maven' entry of corpus.txt is resolved as its sources jar and unpacked under build/corpus/<id>.
@Suppress("UNCHECKED_CAST")
val corpusColumns = rootProject.extra["humanizerCorpusColumns"] as List<List<String>>

val corpusTasks = listOf("core", "small", "extended").associateWith { tier ->
    tasks.register("corpus" + tier.replaceFirstChar(Char::titlecase)) {
        group = "conformance"
        description = "Resolves and unpacks the $tier tier of the conformance corpus."
    }
}

for (columns in corpusColumns.filter { it[5] == "maven" }) {
    val id = columns[0]
    val sources = configurations.create("corpus-$id") {
        isCanBeConsumed = false
        isTransitive = false
    }
    dependencies.add(sources.name, "${columns[6]}:sources@jar")
    val unpack = tasks.register<Sync>("unpackCorpus-$id") {
        from(provider { sources.map { zipTree(it) } })
        include("**/*.java", "META-INF/**/LICENSE*", "META-INF/**/NOTICE*")
        into(layout.buildDirectory.dir("corpus/$id"))
    }
    corpusTasks.getValue(columns[1]).configure { dependsOn(unpack) }
}

// Only individually reviewed, byte-pinned OpenJDK files enter the corpus.
val openJdkManifest = layout.projectDirectory.file("openjdk-25.txt")
val openJdkRows = openJdkManifest.asFile.readLines().map { it.substringBefore('#').trim() }
    .filter(String::isNotEmpty)
val openJdkRevision = openJdkRows.first()
val openJdkFiles = openJdkRows.drop(1).map { it.split(Regex("\\s+")) }.groupBy { it.first() }
val openJdkStaging = layout.buildDirectory.dir("corpus-work/openjdk-25")
val offlineCorpus = gradle.startParameter.isOffline
val downloadOpenJdk = tasks.register("downloadOpenJdkCorpus") {
    inputs.file(openJdkManifest).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(openJdkStaging)
    doLast {
        for ((id, sourceFiles) in openJdkFiles) {
            for ((_, expected, path) in sourceFiles) {
                val target = openJdkStaging.get().file("$id/$path").asFile
                val digest = MessageDigest.getInstance("SHA-256")
                if (target.isFile && HexFormat.of().formatHex(digest.digest(target.readBytes())) == expected) continue
                check(!offlineCorpus) { "OpenJDK corpus needs a verified copy of $path. Run corpusExtended online first." }
                val url = URI("https://raw.githubusercontent.com/openjdk/jdk/$openJdkRevision/$path").toURL()
                val source = url.openConnection().apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                }.getInputStream().use { it.readBytes() }
                check(HexFormat.of().formatHex(digest.digest(source)) == expected) { "OpenJDK source changed at $path" }
                target.parentFile.mkdirs()
                target.writeBytes(source)
            }
        }
    }
}
for ((id, sourceFiles) in openJdkFiles) {
    val prepare = tasks.register<Sync>("unpackCorpus-$id") {
        dependsOn(downloadOpenJdk)
        from(openJdkStaging.map { it.dir(id) })
        include(sourceFiles.map { it[2] })
        into(layout.buildDirectory.dir("corpus/$id"))
    }
    corpusTasks.getValue("extended").configure { dependsOn(prepare) }
}

val commentPreprocessor = configurations.create("corpusCommentPreprocessor") {
    isCanBeConsumed = false
    isTransitive = false
}
dependencies.add(commentPreprocessor.name, "com.igormaznitsa:jcp:7.3.0@jar")
val stripNanojson = tasks.register<JavaExec>("stripNanojsonCorpusComments") {
    group = "conformance"
    description = "Creates a comment-stripped source corpus with Java Comment Preprocessor."
    dependsOn("unpackCorpus-nanojson")
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    classpath = commentPreprocessor
    val source = layout.buildDirectory.dir("corpus/nanojson")
    val target = layout.buildDirectory.dir("corpus/nanojson-stripped")
    inputs.dir(source).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(target)
    args("--c", "--r", "--f:java", "--i:${source.get().asFile}", "--o:${target.get().asFile}")
}
corpusTasks.getValue("small").configure { dependsOn(stripNanojson) }

val proguard = configurations.create("corpusProguard") { isCanBeConsumed = false }
val cfr = configurations.create("corpusCfr") {
    isCanBeConsumed = false
    isTransitive = false
}
val minimalJsonBinary = configurations.create("corpusMinimalJsonBinary") {
    isCanBeConsumed = false
    isTransitive = false
}
val minimalJson = corpusColumns.single { it[0] == "minimal-json" }[6]
dependencies.add(proguard.name, "com.guardsquare:proguard-base:7.8.2")
dependencies.add(cfr.name, "org.benf:cfr:0.152@jar")
dependencies.add(minimalJsonBinary.name, "$minimalJson@jar")

val java25 = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
val obfuscatedJar = layout.buildDirectory.file("corpus-work/minimal-json-obfuscated.jar")
val obfuscationMap = layout.buildDirectory.file("corpus-work/minimal-json-mapping.txt")
val obfuscateMinimalJson = tasks.register<JavaExec>("obfuscateMinimalJsonCorpus") {
    group = "conformance"
    description = "Renames classes and members of the pinned minimal-json binary with ProGuard."
    javaLauncher = java25
    classpath = proguard
    mainClass = "proguard.ProGuard"
    val javaBase = java25.map { it.metadata.installationPath.file("jmods/java.base.jmod") }
    inputs.files(minimalJsonBinary, javaBase)
    outputs.files(obfuscatedJar, obfuscationMap)
    argumentProviders.add(CommandLineArgumentProvider {
        listOf(
            "-injars", minimalJsonBinary.singleFile.path,
            "-outjars", obfuscatedJar.get().asFile.path,
            "-libraryjars", "${javaBase.get().asFile.path}(!**.jar;!module-info.class)",
            "-printmapping", obfuscationMap.get().asFile.path,
            "-keep", "class com.eclipsesource.json.Json",
            "-dontshrink", "-dontoptimize", "-dontpreverify", "-keepattributes", "Signature,InnerClasses,EnclosingMethod"
        )
    })
    doFirst { obfuscatedJar.get().asFile.parentFile.mkdirs() }
    doLast {
        check(obfuscationMap.get().asFile.useLines { lines ->
            lines.filter { it.endsWith(":") }.any { line ->
                line.substringBefore(" -> ") != line.substringAfter(" -> ").removeSuffix(":")
            }
        }) { "ProGuard did not rename any corpus classes" }
    }
}

val decompileMinimalJson = tasks.register<JavaExec>("decompileMinimalJsonCorpus") {
    group = "conformance"
    description = "Decompiles the obfuscated minimal-json classes into Java detector inputs."
    dependsOn(obfuscateMinimalJson)
    javaLauncher = java25
    classpath = cfr
    mainClass = "org.benf.cfr.reader.Main"
    val target = layout.buildDirectory.dir("corpus/minimal-json-obfuscated")
    inputs.file(obfuscatedJar)
    outputs.dir(target)
    args(obfuscatedJar.get().asFile.path, "--outputdir", target.get().asFile.path, "--silent", "true")
    doFirst { target.get().asFile.deleteRecursively() }
    doLast {
        check(target.get().asFile.walkTopDown().any { it.isFile && it.extension == "java" }) {
            "CFR produced no Java corpus inputs"
        }
    }
}
corpusTasks.getValue("small").configure { dependsOn(decompileMinimalJson) }

// Runs: none of these is part of 'build' or 'check'. Each fails when its run has a hard failure.
val calibrationTransforms = listOf("retab", "move-eol-comments", "block-eol-comments", "insert-braces", "mutate")

fun registerRun(taskName: String, tier: String, taskDescription: String, runArguments: List<String>) {
    tasks.register<JavaExec>(taskName) {
        group = "conformance"
        description = taskDescription
        dependsOn(corpusTasks.getValue(tier))
        javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
        classpath = sourceSets["main"].runtimeClasspath
        mainClass = "com.twopiexpressions.humanizer.java.conformance.run.ConformanceMain"
        maxHeapSize = "2g"
        args(
            "--repo", rootDir.path,
            "--corpus", layout.buildDirectory.dir("corpus").get().asFile.path,
            "--out", layout.buildDirectory.get().asFile.path,
            "--tier", tier
        )
        args(runArguments)
    }
}

for (tier in listOf("core", "small", "extended")) {
    val suffix = tier.replaceFirstChar(Char::titlecase)
    registerRun(
        "conformance$suffix",
        tier,
        "Runs the identity transform over the $tier corpus.",
        listOf("--transform", "identity")
    )
    registerRun(
        "calibrate$suffix",
        tier,
        "Runs the calibration transforms over the $tier corpus.",
        listOf("--no-checkers") + calibrationTransforms.flatMap { listOf("--transform", it) }
    )
}
