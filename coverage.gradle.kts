// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.testing.Test
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.w3c.dom.Element

apply(plugin = "jacoco")

val jacocoVersion = extensions.getByType<VersionCatalogsExtension>().named("twopi").findVersion("jacoco").get().requiredVersion
extensions.configure<JacocoPluginExtension> { toolVersion = jacocoVersion }

val coreCoverage = providers.gradleProperty("humanizer.corpusCoverage").map(String::toBoolean).getOrElse(false)
val smallCoverage = providers.gradleProperty("humanizer.smallCorpusCoverage").map(String::toBoolean).getOrElse(false)
val extendedCoverage = providers.gradleProperty("humanizer.extendedCorpusCoverage").map(String::toBoolean).getOrElse(false)
val localCoverage = providers.gradleProperty("humanizer.localCorpusCoverage").map(String::toBoolean).getOrElse(false)
val coreRuns = setOf("conformanceCore", "calibrateCore", "syntaxCore", "engineCore", "engineFlattenedCore", "engineStressCore")
val smallRuns = setOf("engineSmall", "engineFlattenedSmall", "engineLayoutSmall", "engineDocumentationSmall", "engineDirectedFixtures", "engineIsolatedFixtureWidths")
val extendedRuns = setOf("engineExtended", "engineNarrowExtended")
val narrowExtendedSources = listOf(
    "openjdk-jline", "openjdk-xerces", "guava", "caffeine", "protobuf-java", "httpclient5", "commons-compress"
)
rootProject.extra["humanizerNarrowExtendedSources"] = narrowExtendedSources
val corpusRuns = (if (coreCoverage) coreRuns else emptySet()) +
    (if (smallCoverage) smallRuns else emptySet()) +
    (if (extendedCoverage) extendedRuns else emptySet()) +
    (if (localCoverage) setOf("engineLocalCorpus") else emptySet())
val corpusColumns = file("conformance/corpus.txt").readLines()
    .map { it.substringBefore('#').trim() }
    .filter(String::isNotEmpty)
    .map { it.split(Regex("\\s+")) }
extra["humanizerCorpusColumns"] = corpusColumns

fun corpusSources(tier: String): String = corpusColumns.filter { it[1] == tier }.joinToString(", ") { it[0] }
val sourceRoot = rootDir.toPath()
val selfCorpusSourceSets = providers.provider {
    val directories = mutableListOf<File>()
    // Files.walkFileTree does not follow the shared project portals.
    Files.walkFileTree(sourceRoot, object : SimpleFileVisitor<Path>() {
        override fun preVisitDirectory(directory: Path, attributes: BasicFileAttributes): FileVisitResult {
            val name = directory.fileName.toString()
            if (name == "build" || name.startsWith('.')) {
                return FileVisitResult.SKIP_SUBTREE
            }
            val relative = sourceRoot.relativize(directory)
            if (relative.nameCount >= 3 && relative.getName(relative.nameCount - 3).toString() == "src" && name == "java") {
                directories.add(directory.toFile())
                return FileVisitResult.SKIP_SUBTREE
            }
            return FileVisitResult.CONTINUE
        }
    })
    directories.sorted()
}
extra["humanizerSelfCorpusSourceSets"] = selfCorpusSourceSets
val corpusInputs = files(
    "conformance/corpus.txt", "conformance/openjdk-25.txt", "conformance/rule-map.txt", "conformance/triage.txt", "conformance/src/corpus",
    selfCorpusSourceSets
)
fun coveragePaths(property: String): List<File> = providers.gradleProperty(property).orNull.orEmpty()
    .split(File.pathSeparator).filter(String::isNotBlank).map(rootProject::file)

val assertionRecordings = coveragePaths("humanizer.additionalCoverage")
val detectionRecordings = coveragePaths("humanizer.detectionCoverage")
val partialDetection = corpusRuns.isNotEmpty() || detectionRecordings.isNotEmpty()
require(!partialDetection || assertionRecordings.isEmpty()) {
    "Run the assertion-backed and partial-detection reports separately. " +
        "Use humanizer.additionalCoverage for assertion recordings and humanizer.detectionCoverage for detection recordings."
}
val additionalCoverage = if (partialDetection) detectionRecordings else assertionRecordings
val testKitRecording = project(":gradle-plugin").layout.buildDirectory.file("jacoco/functionalTest.exec")
val cliRecording = project(":cli").layout.buildDirectory.file("jacoco/cliProcess.exec")
val union = tasks.register<JacocoReport>("jacocoUnionReport") {
    group = "verification"
    description = "Measures the selected Humanizer coverage evidence."
    reports.xml.required.set(true)
    if (partialDetection) {
        val output = layout.buildDirectory.dir("reports/jacoco/partialDetectionCoverage")
        reports.xml.outputLocation.set(output.map { it.file("jacocoUnionReport.xml") })
        reports.html.outputLocation.set(output.map { it.dir("html") })
    } else {
        executionData(testKitRecording, cliRecording)
        doFirst {
            require(testKitRecording.get().asFile.length() > 0) { "The Gradle functional tests did not record coverage" }
            require(cliRecording.get().asFile.length() > 0) { "The packaged CLI tests did not record coverage" }
        }
    }
}

subprojects {
    val modulePath = path
    pluginManager.withPlugin("java") {
        apply(plugin = "jacoco")
        val jacoco = extensions.getByType<JacocoPluginExtension>()
        jacoco.toolVersion = jacocoVersion
        val production = extensions.getByType<SourceSetContainer>().named("main")
        // The native executable's process test runs code compiled ahead of time, which JaCoCo cannot record, and needs
        // GraalVM and UPX; it is an explicit platform gate outside the ordinary check, so coverage must not pull it in.
        val suites = tasks.withType<Test>().matching {
            it.name != "updateSamples" && it.name != "fixtureDetection" && it.name != "nativeProcessTest"
        }
        val fixtureDetection = tasks.withType<Test>().matching { coreCoverage && it.name == "fixtureDetection" }
        val corpus = tasks.withType<JavaExec>().matching {
            it.name in coreRuns || it.name in smallRuns || it.name in extendedRuns || it.name == "engineLocalCorpus"
        }
        corpus.configureEach {
            enableAssertions = true
            jacoco.applyTo(this)
            inputs.files(corpusInputs).withPropertyName("corpusContent").withPathSensitivity(PathSensitivity.RELATIVE)
        }
        union.configure {
            classDirectories.from(production.map { it.output.classesDirs })
            sourceDirectories.from(production.map { it.allJava.srcDirs })
            val selectedCorpus = corpus.matching { it.name in corpusRuns }
            if (partialDetection) {
                dependsOn(selectedCorpus, fixtureDetection)
                executionData(selectedCorpus)
                executionData(fixtureDetection)
            } else {
                dependsOn(suites)
                if (modulePath != ":gradle-plugin") executionData(suites)
            }
            doFirst {
                val expected = when {
                    partialDetection -> selectedCorpus.toList() + fixtureDetection.toList()
                    modulePath == ":gradle-plugin" -> emptyList()
                    else -> suites.toList()
                }
                for (task in expected) {
                    val recording = task.extensions.getByType<JacocoTaskExtension>().destinationFile
                    require(recording != null && recording.length() > 0) { "Missing JaCoCo recording for ${task.path}" }
                }
            }
        }
    }
}

extra["coverageReviewTask"] = union.name
extra["coverageReviewAdditionalEvidence"] = partialDetection
extra["coverageReviewGaps"] = !partialDetection
extra["coverageReviewLabel"] = when {
    partialDetection -> "partial-detection coverage"
    assertionRecordings.isNotEmpty() -> "expanded assertion-backed test coverage"
    else -> "standard assertion-backed test coverage"
}
extra["coverageReviewEvidenceLimit"] = if (partialDetection) {
    "These suites check selected properties such as reparsing, source preservation, or stable repair. " +
        "The counters measure execution under those checks. Expected repaired output is verified in the separate assertion-backed report."
} else {
    "These suites assert specific expected behavior or output. The counters measure execution during those suites. " +
        "The gap legend in docs/coverage-gaps.md explains the classifications and actions."
}
extra["coverageReviewImportedRecordings"] = additionalCoverage
val packageRoot = "com/twopiexpressions/humanizer/java"
val coverageGroups = linkedMapOf(
    "Annotations" to setOf("annotations", "annotations/processing"),
    "Java source model" to setOf("syntax"),
    "Repair engine" to setOf("engine"),
    "Formatting rules" to setOf("engine/rules"),
    "CLI and shared runner" to setOf("cli"),
    "Gradle plugin" to setOf("gradle"),
    "Conformance tools" to setOf("check", "compare", "corpus", "invariant", "run", "source", "transform", "triage")
        .map { "conformance/$it" }.toSet(),
).mapValues { (_, packages) -> packages.map { "$packageRoot/$it" }.toSet() }
extra["coverageReviewGroups"] = coverageGroups
extra["coverageReviewSuites"] = if (partialDetection) linkedMapOf<String, List<String>>().apply {
    if (localCoverage) {
        put("Additional local corpus", listOf("Read-only repair invariants over local Java sources (`:engine:engineLocalCorpus`)"))
    }
    if (coreCoverage || smallCoverage || extendedCoverage) {
        put("Corpus invariant tests", buildList {
            if (coreCoverage) {
                add("Core identity, syntax and repair conformance (`conformanceCore`, `syntaxCore`, `engineCore`) over ${corpusSources("core")}")
            }
            if (smallCoverage) {
                add("Small source and transformed-source conformance (`:engine:engineSmall`) over ${corpusSources("small")}")
            }
            if (extendedCoverage) {
                add("Extended source conformance (`:engine:engineExtended`) over ${corpusSources("extended")}")
            }
        })
    }
    if (coreCoverage || smallCoverage || extendedCoverage) {
        put("Corpus stress tests", buildList {
            if (coreCoverage) add("Core flattened and fixed-width stress (`engineFlattenedCore`, `engineStressCore`)")
            if (smallCoverage) {
                add("Small corpus with line breaks compacted before repair (`:engine:engineFlattenedSmall`)")
                add("Small corpus under alternate layout and Javadoc settings (`:engine:engineLayoutSmall`, `:engine:engineDocumentationSmall`)")
                add("Curated Java samples at 38 and 72 columns under alternate layout settings (`:engine:engineDirectedFixtures`, `conformance/directed-fixtures.txt`)")
                add("Isolated line-length repairs on curated Java samples at 38 and 72 columns (`:engine:engineIsolatedFixtureWidths`)")
            }
            if (extendedCoverage) {
                add("Selected Extended sources at 44 columns with expanded Javadoc tags (`:engine:engineNarrowExtended`) over ${narrowExtendedSources.joinToString(", ")}")
            }
        })
    }
    if (coreCoverage) {
        put("Component detectors", listOf("Parser fixture declines and repair stability (`:cli:fixtureDetection`)"))
        put("Conformance calibration tests", listOf("Core calibration and mutations (`calibrateCore`)"))
    }
} else linkedMapOf(
    "Unit tests" to listOf(
        "local parser, repair, command and conformance-harness behavior in the module `test` tasks",
        "separately recorded rule tests (`:engine:testRule…` tasks listed in `engine/isolated-rules.txt`)"
    ),
    "Component tests" to listOf(
        "in-process source model, repair engine, shared runner and harness tests in the module `test` tasks",
        "exact Java expectations for isolated rules and alternate rule orders (`:engine:test`, `RuleOrderTest`)"
    ),
    "Executable examples" to listOf(
        "checked before-and-after Java repairs (`:cli:test`, `SamplesTest`)",
        "whole-file and selected-line formatting of a Java sample (`:cli:test`, `MainTest`)"
    ),
    "System/end-to-end tests" to listOf(
        "assembled CLI processes on Java 17 (`:cli:processTest`)",
        "Gradle consumer builds and isolated repair worker (`:gradle-plugin:test`)"
    )
)
extra["coverageReviewExclusions"] = buildList {
    if (partialDetection) {
        add("Unit and component assertions, checked examples, and end-to-end assertions belong to the assertion-backed report.")
        add("Corpus and stress runs beyond the named suites above.")
    } else {
        add("Corpus conformance and stress runs belong to the partial-detection report.")
    }
    add("Native executable runs.")
    if (!localCoverage) add("Optional local Java corpus (`-Phumanizer.localCorpusCoverage=true`).")
}
apply(from = "../gradle-java-conventions/coverage-review.gradle.kts")

val coverageXml = providers.provider { union.get().reports.xml.outputLocation.get().asFile }
if (localCoverage) {
    tasks.named("renderMeasuredCoverage") {
        val summary = project(":engine").layout.buildDirectory.file("reports/conformance/local-corpus.md")
        inputs.file(summary)
        doLast {
            val markdown = coverageXml.get().resolveSibling("coverage.md")
            markdown.appendText("\n" + summary.get().asFile.readText())
        }
    }
}
val branchLines = coverageXml.map { it.resolveSibling("missed-branch-lines.md") }
val branchEvidence = coverageXml.map { it.resolveSibling("coverage-evidence.md") }

data class MissedBranchLine(val path: String, val html: String, val line: Int, val missed: Int, val covered: Int)

tasks.named("renderMeasuredCoverage") {
    inputs.files(coverageXml, branchEvidence)
    inputs.property("branchCoverageGroups", coverageGroups)
    outputs.file(branchLines)
    doLast {
        val parser = DocumentBuilderFactory.newInstance()
        parser.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        val root = parser.newDocumentBuilder().parse(coverageXml.get())
        val packages = root.documentElement.getElementsByTagName("package")
        val byPackage = linkedMapOf<String, List<MissedBranchLine>>()
        for (packageIndex in 0 until packages.length) {
            val pkg = packages.item(packageIndex) as Element
            val packageName = pkg.getAttribute("name")
            val sources = pkg.getElementsByTagName("sourcefile")
            val missedLines = mutableListOf<MissedBranchLine>()
            for (sourceIndex in 0 until sources.length) {
                val source = sources.item(sourceIndex) as Element
                val fileName = source.getAttribute("name")
                val path = "$packageName/$fileName"
                val html = "html/" + packageName.replace('/', '.') + "/$fileName.html"
                val lines = source.getElementsByTagName("line")
                for (lineIndex in 0 until lines.length) {
                    val line = lines.item(lineIndex) as Element
                    val missed = line.getAttribute("mb").toInt()
                    if (missed > 0) {
                        missedLines.add(MissedBranchLine(
                            path, html, line.getAttribute("nr").toInt(), missed, line.getAttribute("cb").toInt()
                        ))
                    }
                }
            }
            val branchCounter = generateSequence(pkg.firstChild) { it.nextSibling }
                .filterIsInstance<Element>().firstOrNull { it.tagName == "counter" && it.getAttribute("type") == "BRANCH" }
            val expected = branchCounter?.getAttribute("missed")?.toInt() ?: 0
            require(missedLines.sumOf { it.missed } == expected) {
                "Source lines in $packageName do not account for all $expected missed branch outcomes"
            }
            if (missedLines.isNotEmpty()) byPackage[packageName] = missedLines
        }
        val catalogued = coverageGroups.values.flatten()
        val unmapped = byPackage.keys - catalogued.toSet()
        require(unmapped.isEmpty() && catalogued.size == catalogued.toSet().size) {
            "Missed branch outcomes must belong to exactly one coverage area. Unmapped packages: $unmapped"
        }
        val byArea = coverageGroups.mapValues { (_, names) ->
            names.flatMap { byPackage[it].orEmpty() }.sortedWith(compareBy({ it.path }, { it.line }))
        }
        branchLines.get().bufferedWriter().use { report ->
            report.appendLine("# Source lines with missed branches")
            report.appendLine()
            report.appendLine(branchEvidence.get().readText().substringAfter('\n').trim())
            report.appendLine()
            report.appendLine("## Branch counts")
            report.appendLine()
            report.appendLine("The missed counts sum to the JaCoCo package totals. Several outcomes can share one line.")
            report.appendLine("JaCoCo XML gives counts per line. Use the code and its callers to identify the specific outcomes.")
            report.appendLine()
            report.appendLine("| Production area | Missed outcomes | Source lines with misses |")
            report.appendLine("| --- | ---: | ---: |")
            for ((area, lines) in byArea) {
                report.appendLine("| $area | ${lines.sumOf { it.missed }} | ${lines.size} |")
            }
            report.appendLine("| **All production modules** | ${byPackage.values.sumOf { lines -> lines.sumOf { it.missed } }} | ${byPackage.values.sumOf { it.size }} |")
            for ((area, lines) in byArea) {
                if (lines.isEmpty()) continue
                report.appendLine()
                report.appendLine("### $area")
                report.appendLine()
                report.appendLine("| Source | Line | Missed | Covered |")
                report.appendLine("| --- | ---: | ---: | ---: |")
                for ((path, html, line, missed, covered) in lines) {
                    report.appendLine("| [`$path`]($html#L$line) | $line | $missed | $covered |")
                }
            }
        }
    }
}
