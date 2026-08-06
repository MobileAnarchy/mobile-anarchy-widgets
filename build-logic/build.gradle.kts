plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    // Not compileOnly: the convention plugin applies Dokka by id, so it must be on the
    // runtime classpath of the plugin, not just its compile classpath.
    implementation(libs.dokka.gradlePlugin)
    implementation(libs.mavenPublish.gradlePlugin)
}
