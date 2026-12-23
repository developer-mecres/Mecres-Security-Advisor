package com.mecres.security.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class OddPermissionHint(
    val keywords: List<String>,
    val unexpected: Set<PermFlag>,
)

/**
 * Curated lists from signed remote config (S10). A bundled copy ships in the app; the
 * last good download replaces it. Keys follow the handoff (section 4, 7, 10, 11, 8).
 */
@Serializable
data class SecurityConfig(
    @SerialName("trusted_stores") val trustedStores: Set<String> = DEFAULT_STORES,
    @SerialName("antivirus_packages") val antivirusPackages: Set<String> = DEFAULT_ANTIVIRUS,
    @SerialName("password_manager_packages") val passwordManagerPackages: Map<String, String> = DEFAULT_PASSWORD_MANAGERS,
    @SerialName("odd_permission_hints") val oddPermissionHints: List<OddPermissionHint> = DEFAULT_HINTS,
    @SerialName("scam_number_patterns") val scamNumberPatterns: List<String> = emptyList(),
    @SerialName("min_supported_version") val minSupportedVersion: Int = 0,
    @SerialName("kill_switches") val killSwitches: Set<String> = emptySet(),
    @SerialName("link_check_enabled") private val linkCheckRequested: Boolean = false,
) {
    /** Online link check is out of v1 (Arif, 2026-12-19). Config can't switch it on. */
    val linkCheckEnabled: Boolean get() = false

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = false }

        val Defaults: SecurityConfig by lazy { SecurityConfig() }

        fun parse(text: String): SecurityConfig = try {
            json.decodeFromString(serializer(), text)
        } catch (_: Exception) {
            Defaults
        }

        /**
         * CHECK AT BUILD: Arif approves the store list; other OEM stores are added by config.
         */
        val DEFAULT_STORES = setOf(
            "com.android.vending",
            "com.sec.android.app.samsungapps",
            "com.xiaomi.mipicks", "com.xiaomi.market", "com.xiaomi.discover",
            "com.heytap.market", "com.oppo.market", "com.vivo.appstore", "com.bbk.appstore",
            "com.huawei.appmarket", "com.hihonor.appmarket", "com.amazon.venezia",
            "com.facebook.system",
        )

        /** Starter list; CHECK AT BUILD against each vendor's Play listing. */
        val DEFAULT_ANTIVIRUS = setOf(
            "com.bitdefender.security",
            "com.avast.android.mobilesecurity",
            "com.avg.android.vpn",
            "com.antivirus",
            "com.kms.free",
            "com.eset.ems2.gp",
            "com.wsandroid.suite",
            "com.symantec.mobilesecurity",
            "com.trendmicro.tmmspersonal",
            "com.quickheal.platform",
            "com.lookout",
            "org.malwarebytes.antimalware",
            "com.sophos.smsec",
        )

        val DEFAULT_PASSWORD_MANAGERS = mapOf(
            "com.x8bit.bitwarden" to "Bitwarden",
            "com.dashlane" to "Dashlane",
            "com.lastpass.lpandroid" to "LastPass",
            "com.onepassword.android" to "1Password",
            "keepass2android.keepass2android" to "Keepass2Android",
            "com.callpod.android_apps.keeper" to "Keeper",
            "proton.android.pass" to "Proton Pass",
            "com.nordpass.android.app.password.manager" to "NordPass",
        )

        val DEFAULT_HINTS = listOf(
            OddPermissionHint(listOf("flashlight", "torch"), setOf(PermFlag.MIC, PermFlag.LOC, PermFlag.NOTIF, PermFlag.SMS)),
            OddPermissionHint(listOf("calculator"), setOf(PermFlag.MIC, PermFlag.CAM, PermFlag.LOC, PermFlag.SMS)),
            OddPermissionHint(listOf("wallpaper"), setOf(PermFlag.MIC, PermFlag.LOC, PermFlag.SMS)),
            OddPermissionHint(listOf("qr scanner", "qr code"), setOf(PermFlag.MIC, PermFlag.SMS)),
        )
    }
}
