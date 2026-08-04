plugins {
    id("mobileanarchy.library")
}

android {
    namespace = "com.mobileanarchy.widgets.joystick"
}

dependencies {
    api(project(":core"))
    implementation(libs.androidx.dynamicanimation)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
