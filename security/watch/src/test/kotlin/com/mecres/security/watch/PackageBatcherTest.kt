package com.mecres.security.watch

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PackageBatcherTest {
    @Test fun `a burst of updates is one batch without repeats`() = runTest {
        val batches = mutableListOf<List<String>>()
        val b = PackageBatcher(backgroundScope) { batches += it }
        listOf("a", "b", "a", "c").forEach { b.add(it); advanceTimeBy(500) }
        assertThat(batches).isEmpty()
        advanceTimeBy(3_000)
        assertThat(batches).containsExactly(listOf("a", "b", "c"))
    }

    @Test fun `changes that never stop are still scanned after the longest wait`() = runTest {
        val batches = mutableListOf<List<String>>()
        val b = PackageBatcher(backgroundScope) { batches += it }
        repeat(16) { b.add("p$it"); advanceTimeBy(1_000) }
        assertThat(batches).isNotEmpty()
        advanceTimeBy(20_000)
        assertThat(batches.flatten()).containsExactlyElementsIn((0 until 16).map { "p$it" })
    }

    @Test fun `a change during a scan is scanned next, never at the same time`() = runTest {
        val batches = mutableListOf<List<String>>()
        var running = 0
        var most = 0
        val b = PackageBatcher(backgroundScope) { most = maxOf(most, ++running); batches += it; delay(10_000); running-- }
        b.add("a")
        advanceTimeBy(3_000)
        b.add("b")
        advanceTimeBy(30_000)
        assertThat(batches).containsExactly(listOf("a"), listOf("b")).inOrder()
        assertThat(most).isEqualTo(1)
    }

    @Test fun `a failed scan is reported and later changes still get one`() = runTest {
        val seen = mutableListOf<List<String>>()
        val reported = mutableListOf<String>()
        val b = PackageBatcher(backgroundScope, failures = { step, _ -> reported += step }) { seen += it; if (seen.size == 1) error("boom") }
        b.add("a")
        advanceTimeBy(3_000)
        b.add("b")
        advanceTimeBy(3_000)
        runCurrent()
        assertThat(reported).containsExactly("live-package-scan")
        assertThat(seen).containsExactly(listOf("a"), listOf("b")).inOrder()
    }
}
