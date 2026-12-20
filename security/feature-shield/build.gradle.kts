plugins { alias(libs.plugins.mecres.android.feature) }
dependencies {
    implementation(project(":security:resources"))
    implementation(project(":security:model"))
    implementation(project(":security:risk"))
    implementation(project(":security:data"))
    implementation(project(":security:alerts"))
    implementation(project(":security:shield"))
    implementation(project(":core:ai"))
    testImplementation(project(":core:testing"))
}
