pluginManagement {
    repositories {
        mavenLocal()
        gradlePluginPortal()
    }
    plugins {
        id("com.2pi-expressions.humanizer.java") version providers.gradleProperty("humanizerVersion").get()
    }
}

rootProject.name = "humanizer-example"
include("app", "library")
