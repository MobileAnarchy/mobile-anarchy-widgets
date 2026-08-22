import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.mobileanarchy.widgets.demo"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mobileanarchy.widgets.demo"
        minSdk = 21
        targetSdk = 36
        versionCode = 4
        versionName = "2.2.0"
    }

    buildFeatures {
        viewBinding = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    // Depending on the modules by project path keeps the demo honest: it only
    // ever sees the same public API a Maven consumer would.
    implementation(project(":joystick"))
    implementation(project(":dpad"))
    implementation(project(":throttle-slider"))
    implementation(project(":dockpanel"))
    implementation(project(":threshold-edittext"))
    implementation(project(":tiles-layout"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
}
