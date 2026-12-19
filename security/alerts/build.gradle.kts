plugins {
    alias(libs.plugins.mecres.android.library)
    alias(libs.plugins.mecres.android.compose)
}
dependencies {
    api(project(":security:risk"))
    implementation(project(":security:resources"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    testImplementation(project(":core:testing"))
}
