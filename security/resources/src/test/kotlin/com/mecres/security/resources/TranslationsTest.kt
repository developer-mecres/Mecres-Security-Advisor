package com.mecres.security.resources

import com.google.common.truth.Truth.assertThat
import com.mecres.core.l10n.AppLocales
import org.junit.Test
import java.io.File

/**
 * The supplied translations stay complete (S5): every language folder has every key of the
 * English files, with the same placeholders. Strings added after the translation round live in
 * values/strings_pending_translation.xml until the translator sends them; that file must stay
 * English-only so nothing gets machine translated.
 */
class TranslationsTest {
    private val res: File by lazy {
        var d: File? = System.getProperty("mecres.repoRoot")?.let(::File) ?: File("").absoluteFile
        while (d != null) {
            val f = File(d, "security/resources/src/main/res")
            if (f.isDirectory) return@lazy f
            val here = File(d, "src/main/res/values/strings.xml")
            if (here.isFile) return@lazy File(d, "src/main/res")
            d = d.parentFile
        }
        error("res folder not found")
    }

    private val translated = listOf("strings.xml", "strings_country_steps.xml")
    private val entry = Regex("""<(string|plurals) name="([^"]+)"([^>]*)>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL)
    private val placeholder = Regex("""%(\d+\$)?[sdf]""")

    private fun read(folder: String, file: String): Map<String, String> {
        val f = File(res, "$folder/$file")
        if (!f.isFile) return emptyMap()
        return entry.findAll(f.readText()).filter { "translatable=\"false\"" !in it.groupValues[3] }
            .associate { it.groupValues[2] to it.groupValues[4] }
    }

    @Test fun `every app language has a folder`() {
        AppLocales.all.forEach { assertThat(File(res, it.resourceFolder).isDirectory).isTrue() }
    }

    @Test fun `every language has every key`() {
        translated.forEach { file ->
            val en = read("values", file).keys
            AppLocales.all.filter { it.tag != "en" }.forEach { loc ->
                val keys = read(loc.resourceFolder, file).keys
                com.google.common.truth.Truth.assertWithMessage("${loc.tag} $file").that(keys).containsExactlyElementsIn(en)
            }
        }
    }

    @Test fun `placeholders match English`() {
        translated.forEach { file ->
            val en = read("values", file)
            AppLocales.all.filter { it.tag != "en" }.forEach { loc ->
                val tr = read(loc.resourceFolder, file)
                en.forEach { (k, v) ->
                    val want = placeholder.findAll(v).map { it.value }.toSet()
                    val got = placeholder.findAll(tr[k] ?: "").map { it.value }.toSet()
                    if (!v.contains("<item")) com.google.common.truth.Truth.assertWithMessage("${loc.tag} $k").that(got).containsExactlyElementsIn(want)
                }
            }
        }
    }

    @Test fun `pending strings are English only and don't clash with translated keys`() {
        val pending = read("values", "strings_pending_translation.xml").keys
        val translatedKeys = translated.flatMap { read("values", it).keys }.toSet()
        assertThat(pending.intersect(translatedKeys)).isEmpty()
        AppLocales.all.filter { it.tag != "en" }.forEach {
            assertThat(File(res, "${it.resourceFolder}/strings_pending_translation.xml").exists()).isFalse()
        }
    }

    @Test fun `legal text stays English only until a lawyer approves it`() {
        AppLocales.all.filter { it.tag != "en" }.forEach {
            assertThat(File(res, "${it.resourceFolder}/strings_legal.xml").exists()).isFalse()
        }
    }
}
