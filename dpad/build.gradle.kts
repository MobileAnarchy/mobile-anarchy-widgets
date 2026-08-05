plugins {
    id("mobileanarchy.library")
}

android {
    namespace = "com.mobileanarchy.widgets.dpad"
}

dependencies {
    api(project(":core"))

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
