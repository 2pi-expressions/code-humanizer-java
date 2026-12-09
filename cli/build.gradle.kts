// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

import java.io.OutputStream
import javax.inject.Inject
import org.graalvm.buildtools.gradle.tasks.BuildNativeImageTask
import org.gradle.jvm.application.tasks.CreateStartScripts
import org.gradle.process.ExecOperations

plugins {
    application
    id("org.graalvm.buildtools.native")
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":syntax"))
    implementation(twopi.picocli)
    annotationProcessor(twopi.picocli.codegen)
}

// The command line runs on JDK 17 or newer, as the engine does; reading a source level needs a JDK at least as new.
tasks.named<JavaCompile>("compileJava") {
    options.release = 17
    // Picocli's code generator writes the commands' reflection metadata for the native executable. It claims only
    // picocli's annotations, so javac's processing lint would report every other annotation as unclaimed.
    options.compilerArgs.addAll(listOf("-Xlint:-processing", "-Aproject=${project.group}/twopi-humanizer-java-cli"))
}
tasks.named<JavaCompile>("compileTestJava") {
    options.release = 25
}

application {
    mainClass = "com.twopiexpressions.humanizer.java.cli.Main"
    applicationName = "2pih4j"
}

// The native settings follow the shared com.2pi-expressions.java-native-cli convention, which this build cannot
// apply because that convention includes this build for its Humanizer plugin. The executable is optimized for size
// and compressed in place by UPX.
graalvmNative {
    toolchainDetection = true
    // A JDK that can build native images, so an installed GraalVM is found whichever JDK runs Gradle.
    val nativeLauncher = javaToolchains.launcherFor {
        languageVersion = java.toolchain.languageVersion
        nativeImageCapable = true
    }
    binaries.configureEach {
        javaLauncher = nativeLauncher
        buildArgs.add("-march=compatibility")
    }
    binaries.named("main") {
        sharedLibrary = false
        imageName = "2pih4j"
        // The encoding setting accepts any charset the JDK knows, so the image keeps them all, not only the standard
        // ones. src/main/resources/META-INF/native-image holds the reachability metadata for javac's message bundles
        // and services, which GraalVM's tracing agent recorded over every command; see the README to refresh it.
        buildArgs.addAll("--no-fallback", "-Os", "-H:+AddAllCharsets")
    }
}

interface NativeExecServices {
    @get:Inject
    val exec: ExecOperations
}

tasks.named<BuildNativeImageTask>("nativeCompile") {
    val services = objects.newInstance<NativeExecServices>()
    val compression = providers.gradleProperty("twopi.native.compression").orElse("upx")
    val upx = providers.gradleProperty("twopi.native.upx").orElse("upx")
    val executable = outputFile
    inputs.property("twopi.native.compression", compression)
    inputs.property("twopi.native.upx", upx)
    doLast {
        when (val mode = compression.get()) {
            "none" -> return@doLast
            "upx" -> Unit
            else -> throw GradleException("twopi.native.compression must be 'upx' or 'none', not '$mode'.")
        }
        val file = executable.get().asFile.path
        try {
            services.exec.exec { commandLine(upx.get(), "--best", "--lzma", "--no-progress", file) }
        } catch (failure: Exception) {
            throw GradleException(
                "UPX could not compress $file. Install UPX, set -Ptwopi.native.upx=PATH, " +
                    "or use -Ptwopi.native.compression=none.", failure
            )
        }
        services.exec.exec { commandLine(upx.get(), "--test", file) }
    }
}

tasks.withType<CreateStartScripts>().configureEach {
    // Gradle derives this name from applicationName by default. The resulting
    // `2PIH4J_OPTS` is not a valid POSIX shell variable because it begins with
    // a digit, so installed launchers would accidentally splice `$2` into the
    // Java command. Keep the short executable name but give its environment
    // integration an ordinary identifier.
    optsEnvironmentVar = "TWOPI_HUMANIZER_JAVA_OPTS"
}

tasks.jar {
    manifest {
        attributes("Implementation-Title" to "2pi Code Humanizer", "Implementation-Version" to project.version)
    }
}

// One jar with the engine and the source model inside, for 'java -jar' where no launcher script is wanted.
val allJar = tasks.register<Jar>("allJar") {
    description = "Assembles the command line with its dependencies into one runnable jar."
    group = "build"
    archiveBaseName = "2pih4j"
    archiveClassifier = "all"
    manifest {
        attributes(
            "Main-Class" to "com.twopiexpressions.humanizer.java.cli.Main",
            "Implementation-Title" to "2pi Code Humanizer",
            "Implementation-Version" to project.version
        )
    }
    from(sourceSets["main"].output)
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith(".jar") }.map { zipTree(it) } })
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "META-INF/MANIFEST.MF")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

val processTests = sourceSets.create("processTest")
tasks.named<JavaCompile>(processTests.compileJavaTaskName) { options.release = 17 }
configurations[processTests.implementationConfigurationName].extendsFrom(configurations.testImplementation.get())
configurations[processTests.runtimeOnlyConfigurationName].extendsFrom(configurations.testRuntimeOnly.get())
val processCoverageAgent = configurations.create("processCoverageAgent") { isTransitive = false }
dependencies.add(processCoverageAgent.name, "org.jacoco:org.jacoco.agent:${twopi.versions.jacoco.get()}:runtime")
val processRecording = layout.buildDirectory.file("jacoco/cliProcess.exec")
val processJava = providers.gradleProperty("humanizer.processTestJava")
    .map { JavaLanguageVersion.of(it.toInt()) }
    .orElse(JavaLanguageVersion.of(17))
val processTest = tasks.register<Test>("processTest") {
    group = "verification"
    description = "Tests the packaged command in a separate Java process."
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(processJava) })
    dependsOn(allJar)
    testClassesDirs = processTests.output.classesDirs
    classpath = processTests.runtimeClasspath
    inputs.file(allJar.flatMap { it.archiveFile })
    inputs.files(processCoverageAgent)
    outputs.file(processRecording)
    systemProperty("humanizer.cliVersion", project.version.toString())
    doFirst {
        val recording = processRecording.get().asFile
        recording.delete()
        systemProperty("humanizer.cliJar", allJar.get().archiveFile.get().asFile.absolutePath)
        systemProperty("humanizer.cliProcessAgent", "-javaagent:${processCoverageAgent.singleFile}=destfile=$recording")
    }
}
tasks.check { dependsOn(processTest) }
tasks.assemble {
    dependsOn(allJar)
}

// Runs the packaged-command tests against the native executable that nativeCompile builds and compresses: the
// executable's qualification on this platform. Like nativeCompile, it is an explicit gate rather than part of check.
tasks.register<Test>("nativeProcessTest") {
    group = "verification"
    description = "Tests the native executable in a separate process."
    testClassesDirs = processTests.output.classesDirs
    classpath = processTests.runtimeClasspath
    val executable = tasks.named<BuildNativeImageTask>("nativeCompile").flatMap { it.outputFile }
    inputs.file(executable)
    systemProperty("humanizer.cliVersion", project.version.toString())
    doFirst {
        systemProperty("humanizer.cliExecutable", executable.get().asFile.absolutePath)
    }
}

tasks.withType<Test>().matching { it.name in setOf("processTest", "nativeProcessTest") }.configureEach {
    val samples = rootProject.layout.projectDirectory.dir("samples")
    inputs.dir(samples.dir("input/java17-javac-boundaries"))
    inputs.dir(samples.dir("expected/java17-javac-boundaries"))
    systemProperty("humanizer.runtimeSamples", samples.asFile.absolutePath)
}

// The native executable's reachability metadata, under src/main/resources/META-INF/native-image, comes from runs of
// the JVM command under GraalVM's tracing agent: every command, the samples, broken, legacy and module sources,
// another encoding, other locales, and a Git working tree. Run this task after a change that may reach new
// reflection, resources or services, then rebuild with nativeCompile and run nativeProcessTest.
tasks.register("nativeMetadata") {
    group = "build"
    description = "Records the native executable's reachability metadata from runs of every command."
    dependsOn(allJar)
    val services = objects.newInstance<NativeExecServices>()
    val launcher = javaToolchains.launcherFor {
        languageVersion = java.toolchain.languageVersion
        nativeImageCapable = true
    }
    val jar = allJar.flatMap { it.archiveFile }
    val metadata = layout.projectDirectory.dir(
        "src/main/resources/META-INF/native-image/com.2pi-expressions.humanizer/twopi-humanizer-java-cli"
    )
    val samples = rootProject.layout.projectDirectory.dir("samples/input")
    val scratch = layout.buildDirectory.dir("native-metadata")
    outputs.upToDateWhen { false }
    doLast {
        val graalJava = launcher.get().executablePath.asFile.path
        val output = metadata.asFile
        val work = scratch.get().asFile
        work.deleteRecursively()
        work.mkdirs()
        output.mkdirs()
        // Start afresh, so that what the command no longer reaches drops out.
        output.resolve("reachability-metadata.json").delete()
        val agent = "-agentlib:native-image-agent=config-merge-dir=${output.path}"
        fun command(directory: File, options: List<String>, vararg arguments: String) {
            services.exec.exec {
                workingDir = directory
                commandLine(listOf(graalJava, agent) + options + listOf("-jar", jar.get().asFile.path) + arguments)
                isIgnoreExitValue = true
                standardOutput = OutputStream.nullOutputStream()
                errorOutput = OutputStream.nullOutputStream()
            }
        }
        fun command(vararg arguments: String) = command(work, listOf(), *arguments)
        fun git(directory: File, vararg arguments: String) {
            services.exec.exec {
                workingDir = directory
                commandLine(listOf("git") + arguments)
            }
        }

        val inputs = samples.asFile.path
        for (simple in listOf("version", "help", "rules", "settings", "unknown-command")) {
            command(simple)
        }
        command("check", "--no-such-option", inputs)
        command("check", inputs)
        command("check", "--brief", "--format", "json", inputs)
        command("check", "--report", work.resolve("report.txt").path, inputs)
        command("repair", "--out", work.resolve("repair").path, inputs)
        command("format", "--out", work.resolve("format").path, inputs)
        command("statistics", inputs)
        command("statistics", "--format", "markdown", inputs)
        command("init", "--out", work.resolve("init/humanizer.yml").path)
        command("skill", "--out", work.resolve("skill").path, inputs)

        val broken = work.resolve("Broken.java").apply { writeText("class Broken {\n") }
        command("check", broken.path)
        for ((language, country) in listOf("de" to "DE", "ja" to "JP", "zh" to "CN")) {
            command(work, listOf("-Duser.language=$language", "-Duser.country=$country"), "check", broken.path)
        }
        val legacy = work.resolve("Legacy.java").apply { writeText("class Legacy {\n    int _ = 1;\n}\n") }
        command("check", legacy.path)
        command("check", "--source-level", "8", legacy.path)
        val module = work.resolve("module/module-info.java")
        module.parentFile.mkdirs()
        module.writeText("module example {\n    requires java.base;\n}\n")
        command("check", module.path)
        // "café" in ISO-8859-1, whose é is not valid UTF-8.
        val latin = work.resolve("Latin.java")
        latin.writeText("class Latin {\n    String name = \"café\";\n}\n", Charsets.ISO_8859_1)
        command("check", "--encoding", "ISO-8859-1", latin.path)

        val repository = work.resolve("repository").apply { mkdirs() }
        git(repository, "init", "--quiet")
        repository.resolve("Tracked.java").writeText("class Tracked {\n    int value=1;\n}\n")
        git(repository, "add", "Tracked.java")
        git(
            repository,
            "-c", "user.name=agent", "-c", "user.email=agent@example.invalid",
            "commit", "--quiet", "--no-gpg-sign", "-m", "base"
        )
        repository.resolve("Tracked.java").writeText("class Tracked {\n    int value=2;\n}\n")
        command(repository, listOf(), "check", "--changed=index")
        command(repository, listOf(), "check", "--lines", "Tracked.java:2")
        command(repository, listOf(), "repair", "--changed=head", "--full-on=never")
        val before = work.resolve("Before.java").apply { writeText("class Tracked {\n    int value=1;\n}\n") }
        command("check", "--compare", before.path, repository.resolve("Tracked.java").path)
        command("check", "--before-tree", repository.path, repository.path)
    }
}

tasks.test {
    useJUnitPlatform { excludeTags("partial-detection") }
    systemProperty("humanizer.repoRoot", rootDir.path)
    inputs.dir(rootDir.resolve("samples")).withPropertyName("samples")
    inputs.dir(layout.projectDirectory.dir("src/test/fixtures")).withPropertyName("fixtures")
}

val fixtureDetection = tasks.register<Test>("fixtureDetection") {
    group = "verification"
    description = "Checks for declines and unstable repairs across parser fixtures."
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform { includeTags("partial-detection") }
    systemProperty("humanizer.repoRoot", rootDir.path)
    inputs.dir(rootDir.resolve("conformance/src/corpus/features")).withPropertyName("featureFixtures")
    inputs.dir(rootDir.resolve("syntax/src/test/fixtures/quirks")).withPropertyName("parserFixtures")
}
tasks.check { dependsOn(fixtureDetection) }

// Rewrites samples/expected from the current behavior, after an intended change; the diff then shows the change.
tasks.register<Test>("updateSamples") {
    description = "Replaces the expected results of the samples with the current ones."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform { excludeTags("partial-detection") }
    filter { includeTestsMatching("com.twopiexpressions.humanizer.java.cli.SamplesTest") }
    systemProperty("humanizer.repoRoot", rootDir.path)
    systemProperty("humanizer.updateSamples", "true")
    outputs.upToDateWhen { false }
}
