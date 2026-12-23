package com.mecres.securityadvisor

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Handoff do-not list, checked on every manifest in the repo (no phone needed). */
class ManifestRulesTest {
    private val root: File = System.getProperty("mecres.repoRoot")?.let(::File)
        ?: generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    private val manifests = root.walkTopDown()
        .onEnter { it.name != "build" && it.name != ".gradle" }
        .filter { it.name == "AndroidManifest.xml" && "/src/main/" in it.invariantSeparatorsPath }
        .toList()

    private fun permissions(f: File): List<Pair<String, String?>> {
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(f)
        val nodes = doc.getElementsByTagName("uses-permission")
        return (0 until nodes.length).map {
            val e = nodes.item(it) as org.w3c.dom.Element
            e.getAttributeNS(ANDROID, "name") to e.getAttributeNS(TOOLS, "node").ifEmpty { null }
        }
    }

    private val requested get() = manifests.flatMap { m -> permissions(m).filter { it.second != "remove" }.map { it.first } }.toSet()

    @Test fun `manifests were found`() {
        assertThat(manifests.map { it.parentFile.parentFile.parentFile.name }).containsAtLeast("security", "scanner", "alerts")
    }

    @Test fun `no forbidden permission is asked for anywhere`() {
        val forbidden = setOf(
            "android.permission.READ_SMS", "android.permission.RECEIVE_SMS", "android.permission.SEND_SMS",
            "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION", "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.READ_CALL_LOG", "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
            "android.permission.BIND_ACCESSIBILITY_SERVICE", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
            "android.permission.FOREGROUND_SERVICE", "android.permission.READ_CONTACTS", "android.permission.RECORD_AUDIO",
            "com.google.android.gms.permission.AD_ID",
        )
        assertThat(requested intersect forbidden).isEmpty()
    }

    @Test fun `the app asks only for what the handoff lists`() {
        assertThat(requested).containsExactly(
            "android.permission.INTERNET",
            "android.permission.QUERY_ALL_PACKAGES",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.SYSTEM_ALERT_WINDOW",
            "android.permission.REQUEST_DELETE_PACKAGES",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.READ_PHONE_STATE",
        )
    }

    @Test fun `the do-not list is also removed from merged library permissions`() {
        val app = permissions(File(root, "app/security/src/main/AndroidManifest.xml")).filter { it.second == "remove" }.map { it.first }
        assertThat(app).containsAtLeast("android.permission.READ_SMS", "android.permission.MANAGE_EXTERNAL_STORAGE", "com.google.android.gms.permission.AD_ID")
    }

    @Test fun `no backup, RTL on, per-app languages, HTTPS only`() {
        val text = File(root, "app/security/src/main/AndroidManifest.xml").readText()
        assertThat(text).contains("android:allowBackup=\"false\"")
        assertThat(text).contains("android:supportsRtl=\"true\"")
        assertThat(text).contains("android:localeConfig=\"@xml/locales_config\"")
        assertThat(File(root, "app/security/src/main/res/xml/network_security_config.xml").readText()).contains("cleartextTrafficPermitted=\"false\"")
        assertThat(File(root, "app/security/src/main/res/xml/locales_config.xml").readText().split("<locale ").size - 1).isEqualTo(35)
    }

    @Test fun `phones without a SIM radio can still install the app`() {
        val text = File(root, "app/security/src/main/AndroidManifest.xml").readText()
        assertThat(text).contains("<uses-feature android:name=\"android.hardware.telephony\" android:required=\"false\" />")
    }

    @Test fun `no accessibility or notification listener service is declared`() {
        val all = manifests.joinToString("\n") { it.readText() }
        assertThat(all).doesNotContain("android.accessibilityservice.AccessibilityService")
        assertThat(all).doesNotContain("android.service.notification.NotificationListenerService")
    }

    @Test fun `call screening service is bound only by the system`() {
        val shield = File(root, "security/feature-shield/src/main/AndroidManifest.xml").readText()
        assertThat(shield).contains("android.permission.BIND_SCREENING_SERVICE")
    }

    @Test fun `no Firebase or ad SDKs in any build file`() {
        val builds = root.walkTopDown().onEnter { it.name != "build" && it.name != ".gradle" }
            .filter { it.name.endsWith(".gradle.kts") || it.name == "libs.versions.toml" }.joinToString("\n") { it.readText() }
        listOf("firebase", "google-services", "play-services-ads", "admob", "applovin", "facebook").forEach {
            assertThat(builds.lowercase()).doesNotContain(it)
        }
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
        const val TOOLS = "http://schemas.android.com/tools"
    }
}
