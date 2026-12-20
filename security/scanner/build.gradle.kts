plugins { alias(libs.plugins.mecres.android.library) }
dependencies {
    api(project(":security:risk"))
    testImplementation(project(":core:testing"))
}
