plugins {
    alias(libs.plugins.mecres.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}
dependencies {
    api(libs.okhttp)
    api(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.okhttp.mockwebserver)
}
