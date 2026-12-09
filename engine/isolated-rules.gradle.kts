// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.tasks.SourceSetContainer
import org.gradle.api.tasks.testing.Test
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.w3c.dom.Element

fun org.w3c.dom.NodeList.elements(): List<Element> = (0 until length).map { item(it) as Element }

val sourceSets = extensions.getByType<SourceSetContainer>()
val tests = sourceSets.named("test")
val production = sourceSets.named("main")
val reportRoot = layout.buildDirectory.dir("reports/jacoco/isolated-rules")
val scopeFile = layout.projectDirectory.file("isolated-rules.txt")
val selections = scopeFile.asFile.readLines().map(String::trim)
    .filter { it.isNotEmpty() && !it.startsWith("#") }
    .map { it.split(Regex("\\s+")) }
require(selections.isNotEmpty() && selections.distinctBy { it.first() }.size == selections.size) {
    "Provide distinct rule IDs in isolated-rules.txt."
}

tasks.named<Test>("test") {
    useJUnitPlatform { excludeTags("isolated-rule") }
}

val ruleReports = selections.map { entry ->
    val id = entry.first()
    val scope = entry.drop(1).toSet()
    require(scope.isNotEmpty()) { "Missing JaCoCo scope for $id" }
    val name = id.split('-').joinToString("") { it.replaceFirstChar(Char::titlecase) }
    val test = tasks.register<Test>("testRule$name") {
        group = "verification"
        description = "Runs $id alone against its expected Java and diagnostics."
        testClassesDirs = tests.get().output.classesDirs
        classpath = tests.get().runtimeClasspath
        javaLauncher = tasks.named<Test>("test").flatMap { it.javaLauncher }
        useJUnitPlatform { includeTags("isolated-rule") }
        filter.includeTestsMatching("*.IsolatedRuleTest." + name.replaceFirstChar(Char::lowercase))
        systemProperty("humanizer.isolatedRule", id)
        systemProperty("humanizer.repoRoot", rootDir.path)
        for (side in listOf("input", "expected")) {
            val fixtures = rootDir.resolve("samples/$side/isolated-$id")
            if (fixtures.isDirectory) {
                inputs.dir(fixtures).withPathSensitivity(PathSensitivity.RELATIVE)
            }
        }
        maxHeapSize = "512m"
    }
    val reportFile = reportRoot.map { it.file("$id.xml") }
    val summary = reportRoot.map { it.file("$id.md") }
    val report = tasks.register<JacocoReport>("reportRule$name") {
        dependsOn(test)
        executionData(test.get())
        classDirectories.from(production.map { main ->
            main.output.classesDirs.asFileTree.matching {
                include(scope.map { "**/" + it.substringBefore('#') + ".class" }.toSet())
            }
        })
        sourceDirectories.from(production.map { it.allJava.srcDirs })
        reports {
            html.required = false
            xml.required = true
            xml.outputLocation = reportFile
        }
    }
    tasks.register("verifyRule$name") {
        group = "verification"
        description = "Requires every implementation branch of $id to be exercised by its own unit tests."
        dependsOn(report)
        inputs.file(reportFile)
        inputs.property("methods", scope.sorted())
        outputs.file(summary)
        doLast {
            val parser = DocumentBuilderFactory.newInstance()
            parser.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            val document = parser.newDocumentBuilder().parse(reportFile.get().asFile)
            val found = mutableSetOf<String>()
            val gaps = mutableListOf<String>()
            var branchCount = 0
            for (owner in document.getElementsByTagName("class").elements()) {
                for (method in owner.getElementsByTagName("method").elements()) {
                    val key = owner.getAttribute("name").substringAfterLast('/') + "#" + method.getAttribute("name")
                    if (key !in scope) continue
                    found += key
                    for (counter in method.getElementsByTagName("counter").elements()) {
                        val covered = counter.getAttribute("covered").toInt()
                        val missed = counter.getAttribute("missed").toInt()
                        when (counter.getAttribute("type")) {
                            "INSTRUCTION" -> if (covered == 0) gaps += "$key was never executed"
                            "BRANCH" -> {
                                branchCount += covered + missed
                                if (missed > 0) {
                                    gaps += "$key${method.getAttribute("desc")} missed $missed of ${covered + missed} branches (line ${method.getAttribute("line")})"
                                }
                            }
                        }
                    }
                }
            }
            check(found == scope) { "$id has no reported methods for ${scope - found}" }
            check(gaps.isEmpty()) { "$id isolated unit coverage failed:\n" + gaps.joinToString("\n") }
            summary.get().asFile.writeText("| `$id` | $branchCount/$branchCount |\n")
            logger.lifecycle("$id isolated unit coverage: $branchCount/$branchCount branches")
        }
    } to summary
}

val verifyIsolatedRuleBranches = tasks.register("verifyIsolatedRuleBranches") {
    group = "verification"
    description = "Verifies all rule-specific branch requirements using independent unit recordings."
    dependsOn(ruleReports.map { it.first })
    inputs.files(ruleReports.map { it.second })
    val index = reportRoot.map { it.file("coverage.md") }
    outputs.file(index)
    doLast {
        index.get().asFile.writeText(
            "# Formatting rules tested in isolation\n\n" +
                "Each row uses only its own unit test recording. It measures the declared rule implementation methods " +
                "in `engine/isolated-rules.txt`.\n\n" +
                "| Rule | Branches exercised |\n| --- | ---: |\n" +
                ruleReports.joinToString("") { it.second.get().asFile.readText() }
        )
    }
}

tasks.named("check") { dependsOn(verifyIsolatedRuleBranches) }
