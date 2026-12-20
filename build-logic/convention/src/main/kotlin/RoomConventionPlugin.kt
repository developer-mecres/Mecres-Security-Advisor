import androidx.room.gradle.RoomExtension
import com.android.build.api.dsl.LibraryExtension
import com.mecres.buildlogic.lib
import com.mecres.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** Room with exported schemas in schemas/ for migration tests (S13). */
class RoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("androidx.room")
        extensions.configure<RoomExtension> { schemaDirectory("$projectDir/schemas") }
        // Migration tests read the exported schemas (S13).
        extensions.findByType(LibraryExtension::class.java)?.sourceSets?.getByName("test")?.assets?.directories?.add("$projectDir/schemas")
        // Merge those assets only after Room has copied the schemas in. Without this, a build with
        // KSP from the build cache can merge an empty schemas/ and MigrationTest can't find 1.json.
        tasks.matching { it.name.startsWith("merge") && it.name.endsWith("UnitTestAssets") }
            .configureEach { dependsOn("copyRoomSchemas") }
        dependencies {
            add("implementation", libs.lib("androidx-room-runtime"))
            add("implementation", libs.lib("androidx-room-ktx"))
            add("ksp", libs.lib("androidx-room-compiler"))
            add("testImplementation", libs.lib("androidx-room-testing"))
        }
        }
    }
}
