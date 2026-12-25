package com.mecres.security.feature.shield

import android.telecom.Call
import android.telecom.CallScreeningService
import com.mecres.core.ui.CaughtErrors
import com.mecres.security.alerts.AndroidAlertPresenter
import com.mecres.security.data.SettingsRepository
import com.mecres.security.risk.SecurityConfigProvider
import com.mecres.security.shield.CallDecision
import com.mecres.security.shield.CallScreeningPolicy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Looks only at the caller's number Android hands us. Never records, never rejects, never
 * reads contacts or the call log. A likely scam keeps ringing (or rings silently if the user
 * chose that) and a warning notification shows.
 */
@AndroidEntryPoint
class ScamCallScreeningService : CallScreeningService() {
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var config: SecurityConfigProvider
    @Inject lateinit var alerts: AndroidAlertPresenter

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> CaughtErrors.report(e) })

    override fun onScreenCall(details: Call.Details) {
        if (details.callDirection != Call.Details.DIRECTION_INCOMING) {
            respond(details, CallResponses.of(CallDecision.Allow, false))
            return
        }
        scope.launch {
            // Android waits only a few seconds for an answer; on any trouble, "allow".
            val r = SafeScreening.answer(BUDGET_MS, CaughtErrors::report) {
                val s = settings.current()
                val policy = CallScreeningPolicy(s.countries.toSet(), s.callBlocklist.toSet(), config.current().scamNumberPatterns, s.silenceScamCalls)
                CallResponses.of(policy.decide(details.handle?.schemeSpecificPart), s.warnScamCalls)
            }
            respond(details, r)
            if (r.warn) runCatching { alerts.scamCallWarning() }.onFailure(CaughtErrors::report)
        }
    }

    private fun respond(details: Call.Details, r: ScreeningAnswer) {
        runCatching {
            val b = CallResponse.Builder().setDisallowCall(r.disallow).setRejectCall(false).setSkipCallLog(false).setSkipNotification(false).setSilenceCall(r.silence)
            respondToCall(details, b.build())
        }.onFailure(CaughtErrors::report)
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object { const val BUDGET_MS = 2_000L }
}
