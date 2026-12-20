package com.mecres.core.telemetry

/**
 * Removes things that must never reach Sentry or PostHog (S9): phone numbers, codes and
 * account numbers, email addresses, links and other apps' package names. Framework and our
 * own class names stay, so crash reports still make sense.
 */
class PiiScrubber(private val ownPackagePrefix: String = "com.mecres.") {
    private val email = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val url = Regex("""(?i)\b(?:https?://|www\.)\S+|\b[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?:com|in|co|net|org|ly|gl|gd|gy|ru|io|me|info|xyz|app|link|su|cc|top|site|online)\b(?:/\S*)?""")
    private val phone = Regex("""\+?\d[\d\s().-]{6,}\d""")
    private val digits = Regex("""\d{4,}""")
    private val pkg = Regex("""\b[a-z][a-z0-9_]*(?:\.[a-zA-Z_][a-zA-Z0-9_]*){2,}\b""")
    private val keepPrefixes = listOf("android.", "androidx.", "java.", "javax.", "kotlin.", "kotlinx.", "dalvik.", "com.android.internal.", "com.google.android.material.")

    fun scrub(input: String): String {
        var s = input
        s = email.replace(s, "[email]")
        s = pkg.replace(s) { m -> if (keep(m.value)) m.value else "[package]" }
        s = url.replace(s) { m -> if (keep(m.value)) m.value else "[link]" }
        s = phone.replace(s, "[number]")
        s = digits.replace(s, "[number]")
        return s
    }

    private fun keep(v: String) = v.startsWith(ownPackagePrefix) || keepPrefixes.any { v.startsWith(it) }
}
