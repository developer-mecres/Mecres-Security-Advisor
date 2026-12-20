plugins { alias(libs.plugins.mecres.jvm.library) }
dependencies {
    api(project(":security:model"))
    implementation(project(":core:common"))
}
