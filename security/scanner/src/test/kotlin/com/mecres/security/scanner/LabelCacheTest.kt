package com.mecres.security.scanner

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LabelCacheTest {
    private val cache = LabelCache()
    private var loads = 0
    private fun get(update: Long = 1, language: String = "en", pkg: String = "com.a") = cache.get(pkg, update, language) { "name ${++loads}" }

    @Test fun `an unchanged app's name is read once`() {
        assertThat(listOf(get(), get(), get())).containsExactly("name 1", "name 1", "name 1")
    }

    @Test fun `an update or a new phone language reads it again`() {
        get()
        assertThat(get(update = 2)).isEqualTo("name 2")
        assertThat(get(update = 2, language = "hi")).isEqualTo("name 3")
    }

    @Test fun `removed apps are forgotten`() {
        get(); get(pkg = "com.b")
        cache.keepOnly(setOf("com.b"))
        get(pkg = "com.b")
        assertThat(loads).isEqualTo(2)
        get()
        assertThat(loads).isEqualTo(3)
    }
}
