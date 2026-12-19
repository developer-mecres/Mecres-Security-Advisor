import com.android.build.api.dsl.LibraryExtension
import com.mecres.buildlogic.MecresBuild
import com.mecres.buildlogic.configureKotlinJvm17
import com.mecres.buildlogic.configureTests
import com.mecres.buildlogic.lib
import com.mecres.buildlogic.libs
import com.mecres.buildlogic.mecresNamespace
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Android library. AGP 9 compiles Kotlin itself (built-in Kotlin), so no
 * org.jetbrains.kotlin.android plugin is applied.
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlinx.kover")
        extensions.configure<LibraryExtension> {
            namespace = mecresNamespace()
            compileSdk {
                version = release(MecresBuild.COMPILE_SDK) { minorApiLevel = MecresBuild.COMPILE_SDK_MINOR }
            }
            defaultConfig {
                minSdk = MecresBuild.MIN_SDK
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            testOptions {
                unitTests.isIncludeAndroidResources = true
                unitTests.isReturnDefaultValues = false
            }
            lint {
                warningsAsErrors = false
                error += listOf("MissingTranslation", "HardcodedText", "RtlHardcoded")
                abortOnError = true
                textReport = true
                textOutput = file("stdout")
            }
        }
        configureKotlinJvm17()
        configureTests()
        dependencies {
            add("implementation", libs.lib("kotlinx-coroutines-android"))
            add("testImplementation", libs.lib("junit"))
            add("testImplementation", libs.lib("truth"))
            add("testImplementation", libs.lib("turbine"))
            add("testImplementation", libs.lib("mockk"))
            add("testImplementation", libs.lib("kotlinx-coroutines-test"))
            add("testImplementation", libs.lib("robolectric"))
            add("testImplementation", libs.lib("androidx-test-core"))
            add("testImplementation", libs.lib("androidx-test-ext-junit"))
        }
        }
    }
}
