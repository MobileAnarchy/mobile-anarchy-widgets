plugins {
    id("mobileanarchy.library")
}

android {
    namespace = "com.mobileanarchy.widgets.core"
}

dependencies {
    api(libs.androidx.core.ktx)
    api(libs.androidx.appcompat)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
