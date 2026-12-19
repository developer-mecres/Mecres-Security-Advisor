plugins {
    alias(libs.plugins.mecres.android.library)
    alias(libs.plugins.mecres.android.compose)
}
dependencies {
    api(project(":core:designsystem"))
    implementation(project(":core:l10n"))
    implementation(project(":core:telemetry"))
    implementation(libs.androidx.compose.material3.adaptive)
    testImplementation(project(":core:testing"))
}
