package com.mecres.core.network

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PinningTest {
    @Test fun `pinned client pins the worker host with a primary and a backup pin`() {
        val pins = listOf("sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "sha256/BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB=")
        val client = NetworkClients.pinned("api.mecres.app", pins)
        assertThat(client.certificatePinner.pins.map { it.pattern }.toSet()).containsExactly("api.mecres.app")
        assertThat(client.certificatePinner.pins).hasSize(2)
    }

    @Test fun `pinning needs a backup pin`() {
        val ex = runCatching { NetworkClients.pinned("api.mecres.app", listOf("sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")) }.exceptionOrNull()
        assertThat(ex).isInstanceOf(IllegalArgumentException::class.java)
    }
}
