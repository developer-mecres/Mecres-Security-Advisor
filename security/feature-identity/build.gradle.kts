plugins { alias(libs.plugins.mecres.android.feature) }
dependencies {
    implementation(project(":security:resources"))
    implementation(project(":security:data"))
    implementation(project(":security:alerts"))
    implementation(project(":security:identity"))
    implementation(project(":security:passwords"))
    implementation(project(":core:l10n"))
}
