plugins {
    alias(libs.plugins.mecres.android.library)
    alias(libs.plugins.mecres.room)
    alias(libs.plugins.mecres.hilt)
    alias(libs.plugins.kotlin.serialization)
}
dependencies {
    api(project(":security:risk"))
    api(project(":security:model"))
    implementation(project(":core:common"))
    api(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(project(":core:testing"))
}
