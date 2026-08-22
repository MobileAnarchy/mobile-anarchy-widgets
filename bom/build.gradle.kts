plugins {
    id("java-platform")
    alias(libs.plugins.maven.publish)
}

// A BOM lets consumers align every widget artifact on one version:
//
//   implementation(platform("com.mobileanarchy.widgets:bom:2.2.0"))
//   implementation("com.mobileanarchy.widgets:joystick")
//   implementation("com.mobileanarchy.widgets:tiles-layout")
dependencies {
    constraints {
        api("${project.property("GROUP")}:core:${project.property("VERSION_NAME")}")
        api("${project.property("GROUP")}:joystick:${project.property("VERSION_NAME")}")
        api("${project.property("GROUP")}:dpad:${project.property("VERSION_NAME")}")
        api("${project.property("GROUP")}:throttle-slider:${project.property("VERSION_NAME")}")
        api("${project.property("GROUP")}:dockpanel:${project.property("VERSION_NAME")}")
        api("${project.property("GROUP")}:threshold-edittext:${project.property("VERSION_NAME")}")
        api("${project.property("GROUP")}:tiles-layout:${project.property("VERSION_NAME")}")
    }
}

fun pomProperty(name: String): String =
    checkNotNull(project.findProperty(name)?.toString()) { "Missing '$name'" }

mavenPublishing {
    configure(com.vanniktech.maven.publish.JavaPlatform())
    publishToMavenCentral()

    pom {
        name.set("MobileAnarchy Widgets - BOM")
        description.set(
            "Bill of materials aligning the versions of every MobileAnarchy Widgets artifact.",
        )
        url.set(pomProperty("POM_URL"))

        licenses {
            license {
                name.set(pomProperty("POM_LICENSE_NAME"))
                url.set(pomProperty("POM_LICENSE_URL"))
            }
        }
        developers {
            developer {
                id.set(pomProperty("POM_DEVELOPER_ID"))
                name.set(pomProperty("POM_DEVELOPER_NAME"))
            }
        }
        scm {
            url.set(pomProperty("POM_SCM_URL"))
            connection.set(pomProperty("POM_SCM_CONNECTION"))
            developerConnection.set(pomProperty("POM_SCM_DEV_CONNECTION"))
        }
    }

    // Matches the library modules: sign only when a key is configured, so a local
    // publishToMavenLocal still works for anyone without the release credentials.
    if (providers.gradleProperty("signingInMemoryKey").isPresent ||
        providers.gradleProperty("signing.keyId").isPresent
    ) {
        signAllPublications()
    }
}
