import com.android.build.api.dsl.ApplicationExtension
import com.mecres.buildlogic.MecresBuild
import com.mecres.buildlogic.MecresVersion
import com.mecres.buildlogic.configureKotlinJvm17
import com.mecres.buildlogic.configureTests
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The app module. Version name is the UTC build date (YYYY.MM.DD); version code is
 * YYYYMMDDNN with NN from version.properties (S8).
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
        pluginManager.apply("com.android.application")
        val propsFile = rootProject.file("version.properties")
        val today = LocalDate.now(ZoneOffset.UTC)
        val appVersion = MecresVersion.fromProperties(
            MecresVersion.readProperties(propsFile),
            today,
        )
        extensions.configure<ApplicationExtension> {
            compileSdk {
                version = release(MecresBuild.COMPILE_SDK) { minorApiLevel = MecresBuild.COMPILE_SDK_MINOR }
            }
            lint {
                abortOnError = true
                // Print every finding into the CI log, since report files can't be downloaded there.
                textReport = true
                textOutput = file("stdout")
            }
            defaultConfig {
                minSdk = MecresBuild.MIN_SDK
                targetSdk = MecresBuild.TARGET_SDK
                versionCode = appVersion.code
                versionName = appVersion.name
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            testOptions { unitTests.isIncludeAndroidResources = true }
        }
        configureKotlinJvm17()
        configureTests()
        tasks.register<BumpVersionTask>("bumpVersionCode") {
            group = "release"
            description = "Writes today's UTC date and the next same-day counter to version.properties."
            file.set(propsFile)
        }
        }
    }
}
