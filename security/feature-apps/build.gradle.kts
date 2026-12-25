plugins { alias(libs.plugins.mecres.android.feature) }
dependencies {
    implementation(project(":security:resources"))
    implementation(project(":security:data"))
    implementation(project(":security:alerts"))
    implementation(libs.sentry.android)
}
