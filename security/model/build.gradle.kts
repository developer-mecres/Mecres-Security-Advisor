plugins {
    alias(libs.plugins.mecres.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}
dependencies {
    api(project(":core:telemetry"))
    implementation(libs.kotlinx.serialization.json)
}
