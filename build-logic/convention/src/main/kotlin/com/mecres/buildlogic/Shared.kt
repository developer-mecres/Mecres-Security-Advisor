package com.mecres.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/** Shared numbers for every module. Changing one changes the whole build. */
object MecresBuild {
    /** AndroidX (Compose BOM 2026.12) needs API 37.1 to compile against; target stays 36. */
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 1
    const val TARGET_SDK = 36
    const val MIN_SDK = 29
    const val NAMESPACE_ROOT = "com.mecres"
}

val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

fun VersionCatalog.lib(alias: String) = findLibrary(alias).get()

fun Project.configureKotlinJvm17() {
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(false)
            freeCompilerArgs.add("-Xjsr305=strict")
        }
    }
}

fun Project.configureTests() {
    tasks.withType<Test>().configureEach {
        testLogging {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
        maxHeapSize = "2g"
        // Real text measuring in Robolectric, so overflow and layout tests mean something.
        systemProperty("robolectric.graphicsMode", "NATIVE")
    }
}

/** Namespace from the Gradle path: :security:risk -> com.mecres.security.risk */
fun Project.mecresNamespace(): String =
    MecresBuild.NAMESPACE_ROOT + path.replace(':', '.').replace('-', '.')
