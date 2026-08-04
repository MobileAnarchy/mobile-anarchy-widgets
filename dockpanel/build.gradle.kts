plugins {
    id("mobileanarchy.library")
}

android {
    namespace = "com.mobileanarchy.widgets.dockpanel"
}

dependencies {
    api(project(":core"))
    implementation(libs.androidx.transition)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
