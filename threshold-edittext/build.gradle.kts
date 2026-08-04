plugins {
    id("mobileanarchy.library")
}

android {
    namespace = "com.mobileanarchy.widgets.edittext"
}

dependencies {
    api(project(":core"))

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
