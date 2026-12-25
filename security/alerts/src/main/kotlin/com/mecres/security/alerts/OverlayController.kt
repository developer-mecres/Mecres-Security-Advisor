package com.mecres.security.alerts

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.window.OnBackInvokedDispatcher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.QuietButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingType
import com.mecres.security.resources.R
import com.mecres.security.risk.FixAction
import com.mecres.security.risk.FixActions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** P1 pop-up over other apps (section 6). Only for P1, one main button, always dismissable. */
interface OverlayController {
    /** Returns false if the pop-up could not be shown; the caller then posts a notification. */
    fun show(finding: Finding): Boolean

    object Noop : OverlayController { override fun show(finding: Finding) = false }
}

/**
 * Adds a TYPE_APPLICATION_OVERLAY card through WindowManager (needs "Display over other apps").
 * CHECK AT BUILD: background start rules on API 34+; if a phone refuses, we fall back to the
 * notification, so nothing is lost.
 */
class WindowOverlayController(
    private val context: Context,
    private val texts: FindingTexts,
    private val onTrustApp: (String) -> Unit,
    private val openSafetyHelp: () -> Unit,
) : OverlayController {
    private val main = Handler(Looper.getMainLooper())

    /** Read and written on the main thread only: one pop-up at a time. */
    private var showing = false

    private companion object {
        const val MAIN_WAIT_MS = 5_000L
        const val MAX_SCREEN_SHARE = 0.85f
    }

    override fun show(finding: Finding): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        if (Looper.myLooper() == Looper.getMainLooper()) return runCatching { add(finding) }.isSuccess
        val done = CompletableDeferred<Boolean>()
        val task = Runnable { done.complete(runCatching { add(finding) }.isSuccess) }
        main.post(task)
        // A frozen main thread must not freeze the scan too: give up and post a notification.
        val shown = runBlocking { withTimeoutOrNull(MAIN_WAIT_MS) { done.await() } }
        if (shown == null) main.removeCallbacks(task)
        return shown == true
    }

    private fun add(finding: Finding) {
        // A second alert while one is up becomes a notification instead of stacking on top.
        check(!showing) { "A pop-up is already showing" }
        val wm = context.getSystemService(WindowManager::class.java)
        val owner = OverlayOwner()
        var root: View? = null
        val close = {
            root?.let { r ->
                root = null
                showing = false
                owner.destroy()
                runCatching { wm.removeView(r) }
            }
            Unit
        }
        val container = AlertRoot(context, close)
        container.setViewTreeLifecycleOwner(owner)
        container.setViewTreeSavedStateRegistryOwner(owner)
        // Drop taps made while another app's window covers the pop-up.
        container.filterTouchesWhenObscured = true
        val view = ComposeView(context)
        view.filterTouchesWhenObscured = true
        view.setContent { MecresTheme { AlertCard(finding, close) } }
        container.addView(view)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }
        owner.start()
        wm.addView(container, params)
        root = container
        showing = true
    }

    /** The words scroll; the buttons stay on screen however long the words or large the text. */
    @Composable
    private fun AlertCard(f: Finding, close: () -> Unit) {
        val t = texts.of(f)
        val maxHeight = (LocalConfiguration.current.screenHeightDp * MAX_SCREEN_SHARE).dp
        Surface(Modifier.fillMaxWidth().padding(20.dp), shape = RoundedCornerShape(28.dp), color = MecresTheme.colors.dialog) {
            Column(Modifier.heightIn(max = maxHeight).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(t.title, style = MaterialTheme.typography.titleLarge)
                    if (f.type.isAppFinding) Text(texts.label(f.subject), style = MaterialTheme.typography.titleSmall)
                    Text(t.body, style = MaterialTheme.typography.bodyMedium)
                    if (f.type == FindingType.SIDELOADED) {
                        Text(context.getString(R.string.alert_risky_remind), style = MaterialTheme.typography.bodySmall, color = MecresTheme.colors.sub)
                    }
                }
                AlertButtons(f, close)
            }
        }
    }

    @Composable
    private fun AlertButtons(f: Finding, close: () -> Unit) {
        when (f.type) {
            FindingType.SIDELOADED -> {
                PrimaryButton(context.getString(R.string.detail_uninstall), { FixIntents.launch(context, FixIntents.forAction(context, FixAction.UNINSTALL, f.subject)); close() }, Modifier.fillMaxWidth())
                SecondaryButton(context.getString(R.string.detail_trust_app), { onTrustApp(f.subject); close() }, Modifier.fillMaxWidth())
                QuietButton(context.getString(R.string.common_not_now), close, Modifier.fillMaxWidth())
            }
            FindingType.SIM_CHANGED -> {
                PrimaryButton(context.getString(R.string.get_help), { openSafetyHelp(); close() }, Modifier.fillMaxWidth())
                SecondaryButton(context.getString(R.string.alert_sim_me), close, Modifier.fillMaxWidth())
            }
            else -> {
                PrimaryButton(context.getString(R.string.common_open_settings), {
                    FixIntents.launch(context, FixIntents.forAction(context, FixActions.primary(f.type), f.subject.takeIf { f.type.isAppFinding }))
                    close()
                }, Modifier.fillMaxWidth())
                QuietButton(context.getString(R.string.common_not_now), close, Modifier.fillMaxWidth())
            }
        }
    }

    /** Holds the pop-up so that Back closes it. */
    private class AlertRoot(context: Context, private val onBack: () -> Unit) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack()
            return true
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            // Android 13+ delivers Back through this dispatcher, not as a key.
            if (Build.VERSION.SDK_INT >= 33) {
                findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { onBack() }
            }
        }
    }

    private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        fun start() {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }
        fun destroy() { registry.currentState = Lifecycle.State.DESTROYED }
    }
}
