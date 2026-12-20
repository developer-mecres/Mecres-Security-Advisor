plugins {
    `kotlin-dsl`
}

group = "com.mecres.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.room.gradlePlugin)
    compileOnly(libs.roborazzi.gradlePlugin)
    compileOnly(libs.kover.gradlePlugin)
    compileOnly(libs.hilt.gradlePlugin)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}

gradlePlugin {
    plugins {
        register("jvmLibrary") { id = "mecres.jvm.library"; implementationClass = "JvmLibraryConventionPlugin" }
        register("androidLibrary") { id = "mecres.android.library"; implementationClass = "AndroidLibraryConventionPlugin" }
        register("androidCompose") { id = "mecres.android.compose"; implementationClass = "AndroidComposeConventionPlugin" }
        register("androidFeature") { id = "mecres.android.feature"; implementationClass = "AndroidFeatureConventionPlugin" }
        register("androidApplication") { id = "mecres.android.application"; implementationClass = "AndroidApplicationConventionPlugin" }
        register("hilt") { id = "mecres.hilt"; implementationClass = "HiltConventionPlugin" }
        register("room") { id = "mecres.room"; implementationClass = "RoomConventionPlugin" }
    }
}
