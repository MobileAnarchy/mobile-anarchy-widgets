pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

// Lets Gradle download the JDK the build asks for instead of requiring contributors to
// install it by hand. See gradle/gradle-daemon-jvm.properties for which one that is.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MobileAnarchyWidgets"

include(":core")
include(":joystick")
include(":dpad")
include(":throttle-slider")
include(":dockpanel")
include(":threshold-edittext")
include(":tiles-layout")
include(":bom")
include(":demo")
