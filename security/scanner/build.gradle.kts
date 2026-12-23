plugins { alias(libs.plugins.mecres.android.library) }
dependencies {
    api(project(":security:risk"))
    testImplementation(project(":core:testing"))
}

// On-device checks: they read the real phone's apps, so they catch false alarms unit tests can't.
dependencies {
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.kotlinx.coroutines.android)
}
