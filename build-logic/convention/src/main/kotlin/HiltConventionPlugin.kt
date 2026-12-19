import com.mecres.buildlogic.lib
import com.mecres.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("com.google.dagger.hilt.android")
        // Hilt 2.61's aggregating javac task reads Kotlin metadata with a copy that stops at 2.4;
        // this project is on Kotlin 2.5, so aggregate in KSP instead (same result, no javac step).
        extensions.configure<dagger.hilt.android.plugin.HiltExtension> { enableAggregatingTask = false }
        dependencies {
            add("implementation", libs.lib("hilt-android"))
            add("ksp", libs.lib("hilt-compiler"))
            add("testImplementation", libs.lib("hilt-android-testing"))
            add("kspTest", libs.lib("hilt-compiler"))
        }
        }
    }
}
