// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import java.nio.file.Files

plugins {
    id("com.gradle.plugin-publish") version "2.2.1"
    `java-gradle-plugin`
}

val functionalCoverageAgent = configurations.create("functionalCoverageAgent") { isTransitive = false }
val functionalCoverage = layout.buildDirectory.file("jacoco/functionalTest.exec")

dependencies {
    // The plugin shares the command line's runner, not its command wiring, so it leaves picocli out.
    implementation(project(":cli")) {
        exclude(group = "info.picocli")
    }
    implementation(project(":engine"))
    implementation(project(":syntax"))
    testImplementation(gradleTestKit())
    testImplementation("org.jacoco:org.jacoco.core:${twopi.versions.jacoco.get()}")
    add(functionalCoverageAgent.name, "org.jacoco:org.jacoco.agent:${twopi.versions.jacoco.get()}:runtime")
}

// Gradle 9 runs on Java 17 or newer, so the plugin's classes target 17; the engine runs in a worker on a newer JDK.
tasks.named<JavaCompile>("compileJava") {
    options.release = 17
}
tasks.named<JavaCompile>("compileTestJava") {
    options.release = 17
}

gradlePlugin {
    website.set("https://github.com/2pi-expressions/code-humanizer-java")
    vcsUrl.set("https://github.com/2pi-expressions/code-humanizer-java.git")
    plugins.configureEach {
        tags.set(listOf("java", "formatting", "style"))
    }
    plugins {
        create("humanizerJava") {
            id = "com.2pi-expressions.humanizer.java"
            implementationClass = "com.twopiexpressions.humanizer.java.gradle.TwoPiHumanizerPlugin"
            displayName = "2pi Code Humanizer"
            description = "Checks and repairs the layout of Java source with the rules of the 2pi Code Humanizer."
        }
    }
}

tasks.named<com.gradle.publish.PublishTask>("publishPlugins") {
    val releaseTag = "v${project.version}"
    val publish = providers.environmentVariable("RELEASE_PUBLISH")
    val authority = providers.environmentVariable("TWOPI_BUILD_AUTHORITY")
    val actions = providers.environmentVariable("GITHUB_ACTIONS")
    val event = providers.environmentVariable("GITHUB_EVENT_NAME")
    val ref = providers.environmentVariable("GITHUB_REF")
    doFirst {
        if (!validateOnly.getOrElse(false)) {
            require(
                publish.orNull == "true" && authority.orNull == "official" &&
                    actions.orNull == "true" && event.orNull == "push" && ref.orNull == "refs/tags/$releaseTag"
            ) { "Plugin publication requires an enabled official GitHub tag push." }
        }
    }
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        if (name == "pluginMaven") {
            artifactId = "twopi-humanizer-java-gradle-plugin"
        }
    }
}

tasks.test {
    // The functional tests run whole Gradle builds with this plugin.
    maxHeapSize = "1g"
    systemProperty("humanizer.repoRoot", rootDir.path)
    inputs.files(rootProject.fileTree("samples/gradle") { exclude("**/build/**", "**/.gradle/**") })
        .withPropertyName("consumerFixture")
    inputs.files(listOf("input", "baselines", "expected").map { rootProject.file("samples/$it/changed-lines/Status.java") })
        .withPropertyName("changedLineFixture")
    inputs.files(functionalCoverageAgent).withPropertyName("functionalCoverageAgent")
    inputs.file("src/test/fixtures/dump-coverage.init.gradle").withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.file(functionalCoverage)
    // The agent records TestKit daemons. The worker fixture instruments its own copy of the worker class.
    extensions.configure<JacocoTaskExtension> { isEnabled = false }
    lateinit var capture: File
    doFirst {
        functionalCoverage.get().asFile.delete()
        capture = Files.createTempFile(temporaryDir.toPath(), "functional-", ".exec").toFile()
        val agent = functionalCoverageAgent.singleFile
        val options = "-javaagent:$agent=destfile=$capture,includes=com.twopiexpressions.humanizer.java.*"
        environment(
            "JAVA_TOOL_OPTIONS",
            listOfNotNull(System.getenv("JAVA_TOOL_OPTIONS"), "-ea:com.twopiexpressions.humanizer.java...", "\"$options\"")
                .joinToString(" ")
        )
        systemProperty("humanizer.functionalCoverage", capture.absolutePath)
        systemProperty("humanizer.workerCoverageRuntime", agent.absolutePath)
    }
    doLast {
        require(capture.length() > 0) { "The functional test JVMs wrote no coverage" }
        capture.copyTo(functionalCoverage.get().asFile, overwrite = true)
        capture.delete()
    }
}
