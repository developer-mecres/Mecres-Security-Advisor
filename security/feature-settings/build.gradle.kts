plugins { alias(libs.plugins.mecres.android.feature) }
dependencies {
    implementation(project(":security:resources"))
    implementation(project(":security:model"))
    implementation(project(":security:risk"))
    implementation(project(":security:data"))
    implementation(project(":security:alerts"))
    implementation(project(":security:identity"))
    implementation(project(":security:integrity"))
    implementation(project(":core:l10n"))
    implementation(project(":core:telemetry"))
    implementation(project(":core:network"))
    implementation(libs.androidx.appcompat)
}
