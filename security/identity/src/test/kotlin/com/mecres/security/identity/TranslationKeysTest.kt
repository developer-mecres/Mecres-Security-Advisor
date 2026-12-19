package com.mecres.security.identity

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/** Every string key the bundled content points to exists in the supplied English strings. */
class TranslationKeysTest {
    private fun resDir(): File {
        var d: File? = System.getProperty("mecres.repoRoot")?.let(::File) ?: File("").absoluteFile
        while (d != null) {
            val f = File(d, "security/resources/src/main/res/values")
            if (f.isDirectory) return f
            d = d.parentFile
        }
        error("resources module not found from ${File("").absolutePath}")
    }

    private val keys: Set<String> by lazy {
        resDir().listFiles()!!.filter { it.extension == "xml" }.flatMap { f ->
            Regex("""<(?:string|plurals) name="([^"]+)"""").findAll(f.readText()).map { it.groupValues[1] }.toList()
        }.toSet()
    }

    @Test fun `country step keys exist`() {
        IdentityCatalogue.bundled().countries.forEach { c ->
            c.steps.forEach {
                assertThat(keys).contains(it.titleKey)
                assertThat(keys).contains(it.bodyKey)
            }
            c.helplines.forEach { h ->
                assertThat(keys).contains(h.nameKey)
                h.webKey?.let { assertThat(keys).contains(it) }
            }
            c.helpStepKeys.forEach { assertThat(keys).contains(it) }
        }
    }

    @Test fun `common and general help keys exist`() {
        val cat = IdentityCatalogue.bundled()
        cat.commonSteps.forEach { assertThat(keys).contains(it.titleKey) }
        cat.help("ZZ").stepKeys.forEach { assertThat(keys).contains(it) }
    }
}
