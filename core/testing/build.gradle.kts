plugins {
    alias(libs.plugins.mecres.android.library)
    alias(libs.plugins.mecres.android.compose)
}
dependencies {
    api(project(":core:common"))
    api(project(":core:ai"))
    api(project(":core:l10n"))
    api(project(":core:designsystem"))
    api(libs.kotlinx.coroutines.test)
    api(libs.junit)
    api(libs.robolectric)
    api(libs.roborazzi)
    api(libs.roborazzi.compose)
    api(libs.roborazzi.junit.rule)
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui.test.junit4)
    implementation(libs.androidx.test.core)
}
