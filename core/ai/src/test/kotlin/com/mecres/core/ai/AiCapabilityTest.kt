package com.mecres.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AiCapabilityTest {
    @Test fun `Gemini Nano is used when the phone has it`() {
        val c = AiCapability.decide(DeviceAiInfo(nanoAvailable = true, totalRamMb = 8000, sdkInt = 35))
        assertThat(c.llm).isEqualTo(LlmEngine.GeminiNano)
        assertThat(c.downloadGemma).isFalse()
    }

    @Test fun `Gemma is downloaded when there is no Nano and enough memory`() {
        val c = AiCapability.decide(DeviceAiInfo(nanoAvailable = false, totalRamMb = 4096, sdkInt = 30))
        assertThat(c.llm).isEqualTo(LlmEngine.Gemma270m)
        assertThat(c.downloadGemma).isTrue()
    }

    @Test fun `low memory phones get the classifier only`() {
        val c = AiCapability.decide(DeviceAiInfo(nanoAvailable = false, totalRamMb = 2048, sdkInt = 29))
        assertThat(c.llm).isEqualTo(LlmEngine.None)
        assertThat(c.downloadGemma).isFalse()
    }

    @Test fun `the classifier is always there`() {
        listOf(true, false).forEach {
            assertThat(AiCapability.decide(DeviceAiInfo(it, 1024, 29)).classifier).isTrue()
        }
    }

    @Test fun `re-check is due after an OS update`() {
        assertThat(AiCapability.needsRecheck(storedForSdk = 34, storedFingerprint = "a", sdkInt = 35, fingerprint = "a")).isTrue()
        assertThat(AiCapability.needsRecheck(35, "a", 35, "b")).isTrue()
        assertThat(AiCapability.needsRecheck(35, "a", 35, "a")).isFalse()
    }
}
