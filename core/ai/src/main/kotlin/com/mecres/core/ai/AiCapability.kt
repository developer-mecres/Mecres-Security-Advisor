package com.mecres.core.ai

enum class LlmEngine { GeminiNano, Gemma270m, None }

data class DeviceAiInfo(val nanoAvailable: Boolean, val totalRamMb: Long, val sdkInt: Int)

data class Capability(val classifier: Boolean, val llm: LlmEngine, val downloadGemma: Boolean)

/**
 * Decided once at first run and re-checked after OS updates (S13a).
 * CHECK AT BUILD: the RAM threshold for Gemma 3 270M; 3 GB is a placeholder until measured.
 */
object AiCapability {
    const val GEMMA_MIN_RAM_MB = 3072L

    fun decide(info: DeviceAiInfo): Capability = when {
        info.nanoAvailable -> Capability(true, LlmEngine.GeminiNano, downloadGemma = false)
        info.totalRamMb >= GEMMA_MIN_RAM_MB -> Capability(true, LlmEngine.Gemma270m, downloadGemma = true)
        else -> Capability(true, LlmEngine.None, downloadGemma = false)
    }

    fun needsRecheck(storedForSdk: Int?, storedFingerprint: String?, sdkInt: Int, fingerprint: String): Boolean =
        storedForSdk != sdkInt || storedFingerprint != fingerprint
}
