// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

pluginManagement {
    includeBuild("../gradle-build-identity")
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "twopi-humanizer-java"

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("twopi") {
            from(files("../gradle-java-conventions/gradle/libs.versions.toml"))
        }
    }
}

include(":twopi-humanizer-java-annotations")
project(":twopi-humanizer-java-annotations").projectDir = file("annotations")
include(":conformance")
include(":syntax")
include(":engine")
include(":cli")
include(":gradle-plugin")
