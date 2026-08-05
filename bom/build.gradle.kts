plugins {
    id("java-platform")
    id("maven-publish")
}

// A BOM lets consumers align every widget artifact on one version:
//
//   implementation(platform("com.mobileanarchy.widgets:bom:2.0.0"))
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

publishing {
    publications {
        register<MavenPublication>("bom") {
            from(components["javaPlatform"])

            groupId = project.property("GROUP") as String
            artifactId = "bom"
            version = project.property("VERSION_NAME") as String

            pom {
                name.set("Mobile Anarchy Widgets - BOM")
                description.set("Bill of materials aligning the versions of every Mobile Anarchy Widgets artifact.")
                url.set(project.property("POM_URL") as String)
                licenses {
                    license {
                        name.set(project.property("POM_LICENSE_NAME") as String)
                        url.set(project.property("POM_LICENSE_URL") as String)
                    }
                }
                developers {
                    developer {
                        id.set(project.property("POM_DEVELOPER_ID") as String)
                        name.set(project.property("POM_DEVELOPER_NAME") as String)
                    }
                }
                scm {
                    url.set(project.property("POM_SCM_URL") as String)
                    connection.set(project.property("POM_SCM_CONNECTION") as String)
                    developerConnection.set(project.property("POM_SCM_DEV_CONNECTION") as String)
                }
            }
        }
    }
}
