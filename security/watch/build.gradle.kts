plugins {
    alias(libs.plugins.mecres.android.library)
    alias(libs.plugins.mecres.hilt)
}
dependencies {
    api(project(":security:risk"))
    api(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.androidx.work.testing)
    testImplementation(project(":core:testing"))
}
