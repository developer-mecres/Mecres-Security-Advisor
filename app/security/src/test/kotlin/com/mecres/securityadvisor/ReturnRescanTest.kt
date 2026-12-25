package com.mecres.securityadvisor

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test

class ReturnRescanTest {
    private val scans = mutableListOf<Rescan>()
    private val reported = mutableListOf<Throwable>()

    private fun rescan(fails: Boolean = false) =
        ReturnRescan(CoroutineScope(Dispatchers.Unconfined), { check(!fails); scans += it }, { reported += it })

    @Test fun `rescans once on return`() = runBlocking<Unit> {
        val r = rescan()
        r.left(Rescan.App("a"))
        r.returned()?.join()
        r.returned()?.join()
        assertThat(scans).containsExactly(Rescan.App("a"))
    }

    @Test fun `a resume without leaving scans nothing`() {
        assertThat(rescan().returned()).isNull()
    }

    @Test fun `a failed scan is reported, not thrown`() = runBlocking<Unit> {
        val r = rescan(fails = true)
        r.left(Rescan.Device)
        r.returned()?.join()
        assertThat(reported).hasSize(1)
    }
}
