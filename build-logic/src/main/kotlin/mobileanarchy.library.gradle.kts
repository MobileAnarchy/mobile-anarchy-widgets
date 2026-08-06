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
    id("org.jetbrains.dokka")
    id("com.vanniktech.maven.publish")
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

// The whole build is pinned to a JDK 23 toolchain, independent of whichever JDK happens to
// run the Gradle daemon. That makes compilation reproducible across machines, and it works
// around two separate tools that cannot cope with a JDK 25 runtime:
//
//   - Robolectric's ASM instrumenter: "Unsupported class file major version 69"
//   - Dokka's embedded Kotlin compiler: "IllegalArgumentException: 25.0.2"
//
// Bytecode is still emitted for Java 17, so consumers are unaffected.
val buildJdk = JavaLanguageVersion.of(23)
val javaToolchains = extensions.getByType<JavaToolchainService>()

extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension> {
    jvmToolchain { languageVersion.set(buildJdk) }
}

// TODO(api-validation): lock the published API surface once the tooling supports AGP 9.
// Both options are currently blocked by AGP 9's built-in Kotlin support:
//   - binary-compatibility-validator keys off the `org.jetbrains.kotlin.android` plugin,
//     which AGP 9 no longer applies, so it registers no tasks at all.
//   - Kotlin's own `abiValidation` DSL compiles against KGP 2.4.10 but fails at runtime
//     with NoSuchMethodError, because AGP bundles an older Kotlin Gradle plugin.
// Explicit API mode still guarantees the surface is deliberate; this would guarantee it is
// also stable. Revisit on the next AGP or KGP bump.

tasks.withType<Test>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(buildJdk) })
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

// Dokka does not auto-detect source sets under AGP 9's built-in Kotlin support, so point
// it at the sources explicitly. Without this it produces an empty documentation set and,
// worse, an empty javadoc jar that still looks like it published correctly.
extensions.configure<org.jetbrains.dokka.gradle.DokkaExtension> {
    moduleName.set(project.name)

    dokkaGeneratorIsolation.set(ProcessIsolation { maxHeapSize.set("2g") })

    dokkaSourceSets.maybeCreate("main").apply {
        displayName.set("android")
        sourceRoots.from(layout.projectDirectory.dir("src/main/kotlin"))
        jdkVersion.set(17)
        // Visibility defaults to public-only, which is exactly the documented contract.
        externalDocumentationLinks.register("android") {
            url.set(uri("https://developer.android.com/reference/"))
            packageListUrl.set(uri("https://developer.android.com/reference/androidx/package-list"))
        }
    }
}

fun pomProperty(name: String): String =
    checkNotNull(project.findProperty(name)?.toString()) {
        "Missing '$name'. Add it to ${project.path}'s gradle.properties."
    }

/**
 * Publishing to Maven Central.
 *
 * The plugin builds the sources jar, builds the javadoc jar from Dokka's output, signs
 * every artifact, and uploads a bundle to the Central Portal — all of which Central
 * requires and none of which is interesting enough to hand-roll.
 *
 * Note: these POM values are read with `findProperty` rather than `providers.gradleProperty`
 * because the coordinates live in each module's own gradle.properties, which the latter
 * cannot see.
 */
mavenPublishing {
    publishToMavenCentral()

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

    // Only sign when a key is actually configured. Without this guard a plain
    // `publishToMavenLocal` on a developer machine fails for want of a signing key,
    // which would make the local sanity check impossible for anyone but the release owner.
    if (providers.gradleProperty("signingInMemoryKey").isPresent ||
        providers.gradleProperty("signing.keyId").isPresent
    ) {
        signAllPublications()
    }
}
