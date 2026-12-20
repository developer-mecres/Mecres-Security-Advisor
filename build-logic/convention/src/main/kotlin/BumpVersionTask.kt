import com.mecres.buildlogic.MecresVersion
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import java.time.LocalDate
import java.time.ZoneOffset

abstract class BumpVersionTask : DefaultTask() {
    @get:OutputFile
    abstract val file: org.gradle.api.provider.Property<java.io.File>

    @TaskAction
    fun bump() {
        val f = file.get()
        val current = MecresVersion.readProperties(f)
        val next = MecresVersion.bump(current, LocalDate.now(ZoneOffset.UTC))
        MecresVersion.writeProperties(f, next)
        logger.lifecycle("version.properties -> date=${next.date} counter=${next.counter}")
    }
}
