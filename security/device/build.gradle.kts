plugins { alias(libs.plugins.mecres.android.library) }
dependencies {
    api(project(":security:risk"))
    implementation(libs.androidx.core.ktx)
    testImplementation(project(":core:testing"))
}
