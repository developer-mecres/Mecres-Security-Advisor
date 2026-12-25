package com.mecres.security.watch

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.mecres.security.risk.FailureReporter
import com.mecres.security.risk.SimInfo
import com.mecres.security.risk.SimSource
import com.mecres.security.risk.reportSafely

/**
 * SIM fingerprint input (section 4). Without READ_PHONE_STATE (optional in onboarding) it reads
 * nothing, and the check decides nothing. ICCID isn't readable on API 29+, and only a hash is kept.
 */
class AndroidSimSource(private val context: Context, private val failures: FailureReporter = FailureReporter.None) : SimSource {
    @SuppressLint("MissingPermission")
    override suspend fun read(): List<SimInfo> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return emptyList()
        // In airplane mode some phones drop or reorder SIMs in this list. No reading means no
        // decision: the stored SIM is kept and the check runs again once airplane mode is off,
        // so a real change is reported then and a false "possible SIM swap" is never shown.
        if (airplaneModeOn()) return emptyList()
        val sm = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
        return runCatching {
            sm.activeSubscriptionInfoList.orEmpty().map {
                SimInfo(
                    subscriptionId = it.subscriptionId,
                    carrierId = it.carrierId,
                    countryIso = it.countryIso.orEmpty(),
                    cardId = it.cardId,
                    mccMnc = it.mccString.orEmpty() + it.mncString.orEmpty(),
                )
            }
        }.onFailure { failures.reportSafely("read-sim", it) }.getOrDefault(emptyList())
    }

    private fun airplaneModeOn(): Boolean =
        runCatching { android.provider.Settings.Global.getInt(context.contentResolver, android.provider.Settings.Global.AIRPLANE_MODE_ON, 0) == 1 }.getOrDefault(false)
}
