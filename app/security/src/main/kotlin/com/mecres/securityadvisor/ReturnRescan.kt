package com.mecres.securityadvisor

import androidx.lifecycle.ViewModel
import com.mecres.security.risk.CheckNow
import com.mecres.security.risk.ScanCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import io.sentry.Sentry
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What a system screen the user was sent to could have changed. */
sealed interface Rescan {
    data class App(val pkg: String) : Rescan
    data object Device : Rescan
    data object Everything : Rescan
}

/**
 * Remembers that the user left to fix something and rescans once when they come back, so the
 * fixed item clears. Thread safe. A failed scan is reported and never crashes; the scanner's own
 * time limits stop a stuck one.
 */
class ReturnRescan(
    private val scope: CoroutineScope,
    private val scan: suspend (Rescan) -> Unit,
    private val report: (Throwable) -> Unit,
) {
    private var pending: Rescan? = null

    @Synchronized
    fun left(what: Rescan) { pending = what }

    /** [left], only when the system screen really opened. */
    fun leftIf(opened: Boolean, what: Rescan) { if (opened) left(what) }

    @Synchronized
    private fun take(): Rescan? = pending.also { pending = null }

    /** Call on resume. Null when the user hadn't left to fix anything. */
    fun returned(): Job? {
        val what = take() ?: return null
        return scope.launch {
            try {
                scan(what)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                report(e)
            }
        }
    }
}

@HiltViewModel
class ReturnRescanViewModel @Inject constructor(coordinator: ScanCoordinator, checkNow: CheckNow, appScope: CoroutineScope) : ViewModel() {
    val rescan = ReturnRescan(
        scope = appScope,
        scan = { what ->
            when (what) {
                is Rescan.App -> coordinator.partialScan(listOf(what.pkg))
                Rescan.Device -> coordinator.deviceCheck()
                Rescan.Everything -> checkNow.run()
            }
        },
        // The class and stack only: a message could name an installed app.
        report = { e ->
            Sentry.captureException(IllegalStateException("return-rescan failed: ${e.javaClass.name}").also { it.stackTrace = e.stackTrace })
        },
    )
}
