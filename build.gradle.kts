// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

import org.gradle.jvm.tasks.Jar
import org.gradle.plugins.signing.SigningExtension

plugins {
    id("com.2pi-expressions.gradle.build-identity")
    base
    id("org.cyclonedx.bom") version "3.6.1" apply false
    id("org.graalvm.buildtools.native") version "1.1.19" apply false
}
apply(from = "coverage.gradle.kts")

val buildIdentity = extensions.extraProperties["twopiBuildIdentity"] as Map<*, *>
fun identityValue(name: String): String = buildIdentity[name]?.toString()
    ?: error("Missing '$name' in twopiBuildIdentity")

val componentName = identityValue("component")
val fullVersion = identityValue("version")
val buildId = identityValue("buildId")
val buildIdScheme = identityValue("buildIdScheme")
val completeness = identityValue("completeness")
val sourceBranch = identityValue("sourceBranch")
val sourceRevision = identityValue("sourceRevision")
val sourceState = identityValue("sourceState")
val buildAuthority = identityValue("authority")
val buildTrigger = identityValue("trigger")
val buildSeries = identityValue("series")

group = "com.2pi-expressions.humanizer"
apply(plugin = "org.cyclonedx.bom")

tasks.named("check") {
    dependsOn("cyclonedxBom")
}

subprojects {
    group = "com.2pi-expressions.humanizer"
    version = rootProject.version

    pluginManager.withPlugin("java") {
        apply(plugin = "maven-publish")

        extensions.configure<JavaPluginExtension> {
            toolchain.languageVersion = JavaLanguageVersion.of(25)
            withSourcesJar()
            withJavadocJar()
        }

        // The annotations stay Java 8 bytecode; the other projects override this where needed.
        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.release = 8
            options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-options"))
        }
        // JUnit 6 requires Java 17.
        tasks.named<JavaCompile>("compileTestJava") {
            options.release = 17
        }
        tasks.withType<Javadoc>().configureEach {
            javadocTool.set(project.extensions.getByType<JavaToolchainService>().javadocToolFor {
                languageVersion.set(JavaLanguageVersion.of(25))
                vendor.set(JvmVendorSpec.ADOPTIUM)
            })
            (options as StandardJavadocDocletOptions).apply {
                addBooleanOption("-no-fonts", true)
                addStringOption("Xdoclint:all,-missing", "-quiet")
            }
        }
        tasks.withType<Jar>().configureEach {
            from(rootProject.files("LICENSE", "NOTICE")) {
                into("META-INF")
            }
            manifest.attributes(
                "Implementation-Title" to "$componentName-${project.name}",
                "Implementation-Version" to fullVersion,
                "2pi-Build-Id" to buildId,
                "2pi-Build-Id-Scheme" to buildIdScheme,
                "2pi-Completeness" to completeness,
                "2pi-Source-Branch" to sourceBranch,
                "2pi-Source-Revision" to sourceRevision,
                "2pi-Source-State" to sourceState,
                "2pi-Build-Authority" to buildAuthority,
                "2pi-Build-Trigger" to buildTrigger,
                "2pi-Build-Series" to buildSeries,
            )
        }

        dependencies {
            "testImplementation"(platform("org.junit:junit-bom:6.1.3"))
            "testImplementation"("org.junit.jupiter:junit-jupiter")
            "testImplementation"("org.assertj:assertj-core:3.27.7")
            "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
        }
        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
        }

        extensions.configure<PublishingExtension> {
            // java-gradle-plugin creates its own "pluginMaven" publication. The conformance harness is not published,
            // The front ends need the engine and the source model at run time, so they are published with them.
            if (project.path !in setOf(":gradle-plugin", ":conformance")) {
                publications.create<MavenPublication>("maven") {
                    artifactId = if (project.name.startsWith("twopi-humanizer-java-")) {
                        project.name
                    } else {
                        "twopi-humanizer-java-${project.name}"
                    }
                    from(components["java"])
                    versionMapping {
                        usage("java-api") { fromResolutionOf("runtimeClasspath") }
                        usage("java-runtime") { fromResolutionResult() }
                    }
                }
            }
            publications.withType<MavenPublication>().configureEach {
                pom {
                    licenses {
                        license {
                            name = "Apache License 2.0"
                            url = "https://www.apache.org/licenses/LICENSE-2.0"
                            distribution = "repo"
                        }
                    }
                }
            }
        }
    }
}

tasks.named("check") {
    dependsOn(subprojects.map { "${it.path}:check" })
}

allprojects {
    pluginManager.withPlugin("maven-publish") {
        val key = providers.environmentVariable("SIGNING_KEY")
        if (path != ":gradle-plugin" && key.isPresent) {
            pluginManager.apply("signing")
            extensions.configure<SigningExtension> {
                isRequired = true
                useInMemoryPgpKeys(key.get(), providers.environmentVariable("SIGNING_PASSWORD").orElse("").get())
                sign(extensions.getByType<PublishingExtension>().publications)
            }
        }
        extensions.configure<PublishingExtension> {
            repositories.maven {
                name = "releaseStaging"
                url = rootProject.layout.buildDirectory.dir("release-maven").get().asFile.toURI()
            }
        }
    }
}

tasks.register("stageMavenPublications") {
    group = "publishing"
    description = "Assembles the versioned artifacts in the local release Maven repository."
    dependsOn(provider {
        allprojects.flatMap { module ->
            module.tasks.withType<org.gradle.api.publish.maven.tasks.PublishToMavenRepository>()
                .filter { it.repository.name == "releaseStaging" }
        }
    })
}

val publicationDescriptions = mapOf(
    ":twopi-humanizer-java-annotations" to "Source-intent annotations for Java imports and package access.",
    ":syntax" to "The formatter's lossless Java source model. Its Java interfaces may change.",
    ":engine" to "Implementation of Java layout rules and repairs. Its Java interfaces may change.",
    ":cli" to "The 2pih4j command and its JVM runner. The runner's Java interfaces may change.",
    ":gradle-plugin" to "Gradle tasks for checking and repairing Java source layout."
)

allprojects {
    pluginManager.withPlugin("maven-publish") {
        extensions.configure<PublishingExtension> {
            publications.withType<MavenPublication>().configureEach {
                val artifactName = providers.provider { artifactId }
                val artifactDescription = if (name.endsWith("PluginMarkerMaven")) {
                    "Gradle plugin marker for Code Humanizer for Java."
                } else {
                    publicationDescriptions.getValue(project.path)
                }
                pom {
                    name.set(artifactName)
                    description.set(artifactDescription)
                    url.set("https://github.com/2pi-expressions/code-humanizer-java")
                    developers {
                        developer {
                            id.set("authors")
                            name.set("The Code Humanizer for Java Authors")
                        }
                    }
                    scm {
                        url.set("https://github.com/2pi-expressions/code-humanizer-java")
                        connection.set("scm:git:https://github.com/2pi-expressions/code-humanizer-java.git")
                    }
                }
            }
        }
    }
}
