plugins { alias(libs.plugins.mecres.android.library) }
dependencies {
    api(project(":security:risk"))
    implementation(project(":security:data"))
    implementation(project(":core:network"))
    implementation(libs.play.integrity)
    testImplementation(project(":core:testing"))
}
