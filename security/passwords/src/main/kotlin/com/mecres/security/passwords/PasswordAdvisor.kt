package com.mecres.security.passwords

/** The three interview questions, as in the prototype (section 10). */
enum class Devices { JUST_THIS_PHONE, TWO_OR_THREE, FOUR_OR_MORE }
enum class OtherDevices { NOTHING_ELSE, WINDOWS_OR_MAC, IPHONE_OR_IPAD }
enum class Browsers { ONLY_CHROME, CHROME_AND_OTHERS, NOT_CHROME }

data class Answers(val devices: Devices, val others: OtherDevices, val browsers: Browsers)

enum class Recommendation { GooglePasswordManager, CrossPlatform }

enum class Tip { TURN_ON_ON_DEVICE_ENCRYPTION, KEEP_ANOTHER_DEVICE_SIGNED_IN, INSTALL_ONE_MANAGER }

/**
 * Chrome on every device and no iPhone/iPad: Google Password Manager is enough, with a nudge
 * to turn on on-device encryption. Otherwise Bitwarden, Dashlane or LastPass (Arif keeps LastPass).
 * The app never asks for or checks a password.
 */
object PasswordAdvisor {
    const val ENCRYPTION_WARNING = "Keep at least one other device signed in, or you could lose access to your saved passwords."

    val crossPlatformChoices = listOf("Bitwarden", "Dashlane", "LastPass")

    fun recommend(a: Answers): Recommendation =
        if (a.browsers == Browsers.ONLY_CHROME && a.others != OtherDevices.IPHONE_OR_IPAD) Recommendation.GooglePasswordManager
        else Recommendation.CrossPlatform

    fun recommendOrNull(d: Devices?, o: OtherDevices?, b: Browsers?): Recommendation? =
        if (d == null || o == null || b == null) null else recommend(Answers(d, o, b))

    fun tips(r: Recommendation): List<Tip> = when (r) {
        Recommendation.GooglePasswordManager -> listOf(Tip.TURN_ON_ON_DEVICE_ENCRYPTION, Tip.KEEP_ANOTHER_DEVICE_SIGNED_IN)
        Recommendation.CrossPlatform -> listOf(Tip.INSTALL_ONE_MANAGER)
    }
}

/** Finds password managers from the installed package list (curated list in remote config). */
class PasswordManagerDetector(private val known: Map<String, String>) {
    fun detect(installed: Set<String>): List<String> {
        val found = known.filterKeys { it in installed }.values.toMutableList()
        if (GMS in installed && CHROME in installed) found += GOOGLE
        return found
    }

    companion object {
        const val GOOGLE = "Google Password Manager"
        const val GMS = "com.google.android.gms"
        const val CHROME = "com.android.chrome"
    }
}
