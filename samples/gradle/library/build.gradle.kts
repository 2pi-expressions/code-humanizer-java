import com.twopiexpressions.humanizer.java.gradle.HumanizerCheck

plugins {
    java
    id("com.2pi-expressions.humanizer.java")
}

tasks.named<HumanizerCheck>("humanizerCheck") {
    setting("max-line-length", 90)
}

abstract class GenerateIdentity : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val file = outputDirectory.file("example/GeneratedIdentity.java").get().asFile
        file.parentFile.mkdirs()
        file.writeText("package example;\n\nclass GeneratedIdentity {\n  int deliberatelyUnformatted;\n}\n")
    }
}

val generateIdentity = tasks.register<GenerateIdentity>("generateIdentity") {
    outputDirectory.set(layout.buildDirectory.dir("generated/identity"))
}

sourceSets {
    main {
        java.srcDir(generateIdentity)
    }
    create("examples")
}

tasks.named("check") {
    dependsOn(sourceSets["examples"].classesTaskName)
}

// This fixture exercises test-source selection and compilation without a test framework.
tasks.test {
    failOnNoDiscoveredTests = false
}
