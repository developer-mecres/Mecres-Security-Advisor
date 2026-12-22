package com.mecres.securityadvisor

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mecres.core.ui.SupportController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.mecres.core.designsystem.DisplayDensity
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.designsystem.ThemeMode
import com.mecres.security.alerts.AndroidAlertPresenter
import com.mecres.security.data.SettingsRepository
import com.mecres.security.feature.shield.ScamShieldPresenter
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** AppCompatActivity so per-app language works on Android 12 and below. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var settings: SettingsRepository

    private val start = mutableStateOf<StartTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        start.value = StartTarget.from(intent)
        // New support replies: on launch and every 15 minutes while the app is on screen.
        val support = SupportController.get(this, "security", BuildConfig.VERSION_NAME)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    support.refresh()
                    delay(SupportController.REFRESH_MS)
                }
            }
        }
        setContent {
            val s by settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val current = s ?: return@setContent
            val mode = when (current.theme) { "dark" -> ThemeMode.DARK; "light" -> ThemeMode.LIGHT; else -> ThemeMode.FOLLOW_PHONE }
            val density = if (current.density == "compact") DisplayDensity.COMPACT else DisplayDensity.COMFORTABLE
            MecresTheme(mode, density) {
                AppShell(current, start.value) { start.value = null }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as? SecurityAdvisorApp)?.onAppOpened()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        start.value = StartTarget.from(intent)
    }

    companion object {
        const val EXTRA_DEST = "com.mecres.securityadvisor.DEST"
        const val DEST_HELP = "help"

        fun intent(context: Context, dest: String): Intent =
            Intent(context, MainActivity::class.java).putExtra(EXTRA_DEST, dest).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}

/** Where the app should open: a shared text, a notification's finding, or the safety help page. */
sealed interface StartTarget {
    data class Share(val text: String) : StartTarget
    data class FindingTarget(val id: Long) : StartTarget
    data object Help : StartTarget

    companion object {
        fun from(i: Intent?): StartTarget? = when {
            i == null -> null
            i.action == Intent.ACTION_SEND && i.type == "text/plain" ->
                ScamShieldPresenter.fromShare(i.getStringExtra(Intent.EXTRA_TEXT), i.getStringExtra(Intent.EXTRA_SUBJECT))?.let(::Share)
            i.hasExtra(AndroidAlertPresenter.EXTRA_FINDING_ID) -> FindingTarget(i.getLongExtra(AndroidAlertPresenter.EXTRA_FINDING_ID, 0))
            i.getStringExtra(MainActivity.EXTRA_DEST) == MainActivity.DEST_HELP -> Help
            else -> null
        }
    }
}
