package com.mecres.security.risk

import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.DeviceState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags
import com.mecres.security.model.PlayProtect
import com.mecres.security.model.SecurityConfig
import com.mecres.security.model.Severity
import com.mecres.security.model.WifiSecurity
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Fixed subjects for device findings. These are stored; never rename. */
object DeviceSubject {
    const val DEVELOPER_OPTIONS = "device:developer_options"
    const val USB_DEBUGGING = "device:usb_debugging"
    const val SCREEN_LOCK = "device:screen_lock"
    const val SECURITY_PATCH = "device:security_patch"
    const val SIM = "device:sim"
    const val WIFI = "device:wifi"
    const val ANTIVIRUS = "device:antivirus"
}

data class Candidate(
    val type: FindingType,
    val subject: String,
    val severity: Severity,
    /** True when the user's own choice ("I trust this app") lowers an open finding. */
    val lowersExisting: Boolean = false,
)

data class ScanInput(
    val apps: List<AppSnapshot>,
    /** Packages known before this scan; null on the very first scan. */
    val knownPackages: Set<String>?,
    val device: DeviceState,
    val config: SecurityConfig,
    val simChanged: Boolean,
    val playProtect: PlayProtect,
    val today: LocalDate,
    val defaultSmsPackage: String? = null,
    /** Access each known app held at the last scan. An app missing here has no "before" to compare. */
    val previousFlags: Map<String, PermFlags> = emptyMap(),
    /** For "installed recently"; null means no app counts as recent. */
    val now: Instant? = null,
)

object PatchAge {
    fun severity(patch: LocalDate?, today: LocalDate): Severity? {
        patch ?: return null
        val days = ChronoUnit.DAYS.between(patch, today)
        return when {
            days > 180 -> Severity.P2
            days > 90 -> Severity.P3
            else -> null
        }
    }
}

/** Section 6 table. Produces candidates; [FindingReconciler] turns them into stored findings. */
class RiskEngine(private val ownPackage: String) {
    fun evaluate(input: ScanInput): List<Candidate> {
        val out = mutableListOf<Candidate>()
        input.apps.filter { it.packageName != ownPackage }.forEach { out += appCandidates(it, input) }
        out += deviceCandidates(input)
        return out
    }

    private fun appCandidates(app: AppSnapshot, input: ScanInput): List<Candidate> {
        val out = mutableListOf<Candidate>()
        val isNew = input.knownPackages != null && app.packageName !in input.knownPackages
        val accessSeverity = if (isNew) Severity.P1 else Severity.P2
        val preinstalled = app.isSystem || app.isUpdatedSystem
        val pkg = app.packageName

        val source = InstallSource.describe(app, input.config.trustedStores)
        if (source == SourceKind.OUTSIDE_STORE || source == SourceKind.TRANSFERRED) {
            out += if (app.userTrusted || source == SourceKind.TRANSFERRED) {
                Candidate(FindingType.SIDELOADED, pkg, Severity.P3, lowersExisting = true)
            } else {
                Candidate(FindingType.SIDELOADED, pkg, accessSeverity)
            }
        }
        if (!preinstalled) {
            val risky = source == SourceKind.OUTSIDE_STORE || isRecent(app, input.now)
            fun severity(flag: PermFlag) = if (risky && newlyGranted(app, flag, input)) Severity.P1 else accessSeverity
            if (PermFlag.A11Y in app.flags) out += Candidate(FindingType.ACCESSIBILITY, pkg, severity(PermFlag.A11Y))
            if (PermFlag.NOTIF in app.flags) out += Candidate(FindingType.NOTIFICATION_ACCESS, pkg, severity(PermFlag.NOTIF))
            if (PermFlag.SMS in app.flags && pkg != input.defaultSmsPackage) {
                out += Candidate(FindingType.SMS_READ, pkg, accessSeverity)
            }
        }
        if (PermFlag.INSTALL_UNKNOWN in app.flags) out += Candidate(FindingType.INSTALL_UNKNOWN_APPS, pkg, Severity.P2)
        if (OddAccess.unexpected(app, input.config.oddPermissionHints).isNotEmpty()) {
            out += Candidate(FindingType.ODD_SENSOR_ACCESS, pkg, Severity.P3)
        }
        return out
    }

    /** Switched on since the last scan, for an app that was already here and that the user doesn't vouch for. */
    private fun newlyGranted(app: AppSnapshot, flag: PermFlag, input: ScanInput): Boolean {
        val before = input.previousFlags[app.packageName] ?: return false
        return !app.userTrusted && flag in app.flags && flag !in before
    }

    /** An install time in the future (the clock was changed) counts as recent. */
    private fun isRecent(app: AppSnapshot, now: Instant?): Boolean =
        now != null && Duration.between(app.firstInstall, now) <= RECENT_INSTALL

    private fun deviceCandidates(input: ScanInput): List<Candidate> {
        val d = input.device
        val out = mutableListOf<Candidate>()
        if (d.developerOptions == true) out += Candidate(FindingType.DEVELOPER_OPTIONS, DeviceSubject.DEVELOPER_OPTIONS, Severity.P3)
        if (d.usbDebugging == true) out += Candidate(FindingType.USB_DEBUGGING, DeviceSubject.USB_DEBUGGING, Severity.P2)
        if (d.screenLockSecure == false) out += Candidate(FindingType.NO_SCREEN_LOCK, DeviceSubject.SCREEN_LOCK, Severity.P1)
        PatchAge.severity(d.securityPatch, input.today)?.let {
            out += Candidate(FindingType.OLD_SECURITY_PATCH, DeviceSubject.SECURITY_PATCH, it)
        }
        if (input.simChanged) out += Candidate(FindingType.SIM_CHANGED, DeviceSubject.SIM, Severity.P1)
        if (d.wifi == WifiSecurity.OPEN) out += Candidate(FindingType.OPEN_WIFI, DeviceSubject.WIFI, Severity.P2)
        // A device check passes no apps, only the known package names.
        val hasAntivirus = input.apps.any { it.packageName in input.config.antivirusPackages } ||
            (input.apps.isEmpty() && input.knownPackages.orEmpty().any { it in input.config.antivirusPackages })
        if (!hasAntivirus && input.playProtect == PlayProtect.OFF) {
            out += Candidate(FindingType.NO_ANTIVIRUS, DeviceSubject.ANTIVIRUS, Severity.P2)
        }
        return out
    }

    private companion object { val RECENT_INSTALL: Duration = Duration.ofDays(3) }
}
