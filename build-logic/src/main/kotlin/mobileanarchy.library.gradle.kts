import com.android.build.api.dsl.LibraryExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Shared configuration for every published widget module: Android library setup,
 * Kotlin options, strict explicit API mode, and Maven publishing coordinates.
 *
 * A module only has to declare its own `namespace`, its dependencies, and the
 * `POM_ARTIFACT_ID` / `POM_NAME` / `POM_DESCRIPTION` properties in its gradle.properties.
 */
plugins {
    // AGP 9 has built-in Kotlin support, so there is no separate kotlin-android plugin.
    id("com.android.library")
    id("maven-publish")
}

extensions.configure<LibraryExtension> {
    compileSdk = 36

    defaultConfig {
        minSdk = 21
        consumerProguardFiles("consumer-rules.pro")
    }

    buildFeatures {
        buildConfig = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Ship sources and javadoc so IDE navigation works for consumers.
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // Version-currency nags, not defects. A pinned toolchain is the point of a
        // reproducible build; upgrades are a deliberate act, not a lint failure.
        disable += setOf(
            "GradleDependency",
            "NewerVersionAvailable",
            "AndroidGradlePluginVersion",
        )
    }
}

// Robolectric instruments bytecode with ASM, which cannot read class files newer than
// the ASM release it ships with. Running the test JVM on JDK 25 fails with
// "Unsupported class file major version 69" before a single assertion runs, so unit
// tests are pinned to a JDK the instrumenter understands. Production code is unaffected.
val javaToolchains = extensions.getByType<JavaToolchainService>()
tasks.withType<Test>().configureEach {
    javaLauncher.set(
        javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(23))
        },
    )
}

tasks.withType<KotlinCompile>().configureEach {
    // Explicit API mode governs what we publish, so it applies to main source only.
    // Holding test code to it just means writing `public` in front of every @Test.
    val isTestCompilation = name.contains("UnitTest") || name.contains("AndroidTest")

    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        if (!isTestCompilation) {
            // A published library should never leak an inferred public type or an
            // undeclared visibility modifier.
            freeCompilerArgs.addAll("-Xexplicit-api=strict")
        }
    }
}

// Note: these are read with `findProperty` rather than `providers.gradleProperty` on
// purpose. The latter only sees the root and home gradle.properties, while the POM
// coordinates live in each module's own gradle.properties.
fun pomProperty(name: String): String =
    checkNotNull(project.findProperty(name)?.toString()) {
        "Missing '$name'. Add it to ${project.path}'s gradle.properties."
    }

afterEvaluate {
    extensions.configure<PublishingExtension> {
        publications {
            register<MavenPublication>("release") {
                from(components["release"])

                groupId = pomProperty("GROUP")
                artifactId = pomProperty("POM_ARTIFACT_ID")
                version = pomProperty("VERSION_NAME")

                pom {
                    name.set(pomProperty("POM_NAME"))
                    description.set(pomProperty("POM_DESCRIPTION"))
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
            }
        }
    }
}
