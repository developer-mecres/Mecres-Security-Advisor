package com.mecres.security.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.PermissionRow
import com.mecres.core.ui.PermissionRowStrings
import com.mecres.core.ui.PermissionState
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.QuietButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.core.ui.SectionLabel
import com.mecres.security.alerts.FixIntents
import com.mecres.security.device.AndroidPhoneState
import com.mecres.security.device.Maker
import com.mecres.security.feature.settings.CountriesScreen
import com.mecres.security.identity.IdentityCatalogue
import com.mecres.security.resources.R

data class OnboardingResult(val countries: List<String>, val consent: String, val autostartConfirmed: Boolean, val shortcutsConfirmed: Boolean)

/** The whole onboarding, one step at a time. [onFinish] saves and starts the first check. */
@Composable
fun OnboardingScreen(
    catalogue: IdentityCatalogue,
    simIso: String?,
    initialCountries: List<String>,
    savedAutostart: Boolean,
    savedShortcuts: Boolean,
    onLanguage: () -> Unit,
    onSupport: () -> Unit,
    onPolicy: () -> Unit,
    onFinish: (OnboardingResult) -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var countries by rememberSaveable { mutableStateOf(initialCountries) }
    var consentChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var autostart by rememberSaveable { mutableStateOf(savedAutostart) }
    var shortcuts by rememberSaveable { mutableStateOf(savedShortcuts) }
    when (OnboardingFlow.steps[step]) {
        Step.Welcome -> WelcomeStep(onLanguage, onSupport, onPolicy) { step = 1 }
        Step.Countries -> Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
            Text(stringResource(R.string.onb_where), Modifier.padding(horizontal = MecresTheme.sizes.pad), style = MaterialTheme.typography.headlineSmall)
            Box(Modifier.weight(1f)) {
                CountriesScreen(catalogue, countries, simIso, stringResource(R.string.common_continue)) { picked -> countries = picked; step = 2 }
            }
            Dots(1)
        }
        Step.Privacy -> PrivacyStep(OnboardingFlow.askConsent(simIso), consentChoice, { consentChoice = it }, onPolicy) { step = 3 }
        Step.Permissions -> PermissionsStep(autostart, shortcuts, { autostart = it }, { shortcuts = it }) {
            onFinish(OnboardingResult(countries, OnboardingFlow.consentAtFinish(simIso, consentChoice), autostart, shortcuts))
        }
    }
}

/** The content scrolls; the main button stays on screen at every size and font scale. */
@Composable
private fun PinnedStep(gap: Int, footer: @Composable () -> Unit, content: @Composable () -> Unit) {
    val pad = MecresTheme.sizes.pad
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(pad), verticalArrangement = Arrangement.spacedBy(gap.dp)) { content() }
        Column(Modifier.fillMaxWidth().padding(start = pad, end = pad, bottom = pad)) { footer() }
    }
}

@Composable
private fun Dots(active: Int) {
    val c = MecresTheme.colors
    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        repeat(3) { i -> Box(Modifier.height(8.dp).width(if (i == active) 20.dp else 8.dp).background(if (i == active) c.pri else c.line, RoundedCornerShape(4.dp))) }
    }
}

@Composable
private fun PromiseCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, link: String, onLink: () -> Unit) {
    val c = MecresTheme.colors
    Row(Modifier.fillMaxWidth().background(c.card, RoundedCornerShape(20.dp)).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(44.dp).background(c.cont, RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = c.onCont) }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, color = c.sub, style = MaterialTheme.typography.bodyMedium)
            QuietButton(link, onLink)
        }
    }
}

/** Welcome (prototype "onb1"). */
@Composable
fun WelcomeStep(onLanguage: () -> Unit, onSupport: () -> Unit, onPolicy: () -> Unit, onNext: () -> Unit) {
    val c = MecresTheme.colors
    PinnedStep(12, footer = {
        Dots(0)
        PrimaryButton(stringResource(R.string.common_get_started), onNext, Modifier.fillMaxWidth())
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SecondaryButton(stringResource(R.string.common_change_language), onLanguage, icon = Icons.Filled.Language)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Stacked product lockup (branding/README.md): large Mecres symbol, MECRES in spaced capitals, product name.
            Image(painterResource(if (c.isDark) R.drawable.ic_mecres_symbol_dark else R.drawable.ic_mecres_symbol_light), null, Modifier.size(112.dp))
            Text(stringResource(R.string.brand_company), color = c.sub, style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 4.sp))
            Text(stringResource(R.string.product_name), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(stringResource(R.string.common_ad_free_badge), Modifier.background(c.pill, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 6.dp), color = c.onPill, style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.onb_tagline), textAlign = TextAlign.Center)
        }
        PromiseCard(Icons.Filled.Block, stringResource(R.string.onb_adfree_title), stringResource(R.string.common_ad_free_full), stringResource(R.string.common_help_support), onSupport)
        PromiseCard(Icons.Filled.Lock, stringResource(R.string.set_promise_sub), stringResource(R.string.promise_exceptions), stringResource(R.string.common_privacy_policy), onPolicy)
    }
}

/** Privacy (prototype "onb3"); the consent card only in the EU, EEA and UK. */
@Composable
fun PrivacyStep(askConsent: Boolean, choice: Boolean?, onChoice: (Boolean) -> Unit, onPolicy: () -> Unit, onNext: () -> Unit) {
    PinnedStep(12, footer = {
        Dots(2)
        PrimaryButton(stringResource(R.string.common_continue), onNext, Modifier.fillMaxWidth())
    }) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Image(painterResource(R.drawable.ic_shield_mark), null, Modifier.size(100.dp)) }
        Text(stringResource(R.string.set_promise_sub), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.promise_exceptions))
        QuietButton(stringResource(R.string.common_privacy_policy), onPolicy)
        if (askConsent) {
            MecresCard {
                Text(stringResource(R.string.consent_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.consent_body))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Equal weight for both answers: neither is pre-selected (GDPR opt-in).
                    if (choice == true) PrimaryButton(stringResource(R.string.consent_allow), { onChoice(true) }) else SecondaryButton(stringResource(R.string.consent_allow), { onChoice(true) })
                    if (choice == false) PrimaryButton(stringResource(R.string.consent_deny), { onChoice(false) }) else SecondaryButton(stringResource(R.string.consent_deny), { onChoice(false) })
                }
            }
        }
    }
}

fun readPermStatus(context: Context, autostart: Boolean, shortcuts: Boolean): PermStatus {
    val notif = if (Build.VERSION.SDK_INT >= 33) ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    else androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
    return PermStatus(
        notifications = notif,
        overlay = Settings.canDrawOverlays(context),
        phone = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED,
        unrestricted = AndroidPhoneState(context).isIgnoringBatteryOptimizations(),
        isXiaomi = Maker.isXiaomiFamily(),
        autostartConfirmed = autostart,
        shortcutsConfirmed = shortcuts,
    )
}

/** Permissions (prototype "perms"): Needed vs Optional; Allow turns green Done; Xiaomi rows are confirmed by the user. */
@Composable
fun PermissionsStep(
    autostart: Boolean,
    shortcuts: Boolean,
    onAutostart: (Boolean) -> Unit,
    onShortcuts: (Boolean) -> Unit,
    fromSettings: Boolean = false,
    onStart: () -> Unit,
) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var opened by rememberSaveable { mutableStateOf(setOf<PermId>()) }
    var confirming by remember { mutableStateOf<PermId?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(o)
        onDispose { lifecycle.removeObserver(o) }
    }
    val askRuntime = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val rows = remember(tick, autostart, shortcuts, opened) { PermissionRows.of(readPermStatus(ctx, autostart, shortcuts), opened) }
    val strings = PermissionRowStrings(
        done = stringResource(R.string.common_done),
        pleaseCheck = stringResource(R.string.perm_please_check),
        confirm = stringResource(R.string.perm_selfconf_yes),
        userConfirmed = stringResource(R.string.perm_said_on),
    )
    fun act(id: PermId) {
        when (id) {
            PermId.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= 33) askRuntime.launch(Manifest.permission.POST_NOTIFICATIONS) else FixIntents.launch(ctx, FixIntents.appDetails(ctx))
            PermId.OVERLAY -> FixIntents.launch(ctx, FixIntents.overlayPermission(ctx))
            PermId.PHONE -> askRuntime.launch(Manifest.permission.READ_PHONE_STATE)
            PermId.BATTERY -> FixIntents.launch(ctx, FixIntents.battery(ctx))
            PermId.AUTOSTART -> { opened = opened + id; FixIntents.launch(ctx, FixIntents.xiaomiAutostart()) }
            PermId.SHORTCUTS -> { opened = opened + id; FixIntents.launch(ctx, FixIntents.xiaomiPermissionEditor(ctx)) }
        }
    }
    @Composable fun Rows(list: List<PermRow>) = list.forEach { r ->
        val (t, d) = texts(r.id)
        PermissionRow(t, d, stringResource(R.string.common_allow), r.state, strings, { act(r.id) }, { confirming = r.id })
    }
    PinnedStep(10, footer = {
        PrimaryButton(stringResource(if (fromSettings) R.string.common_done else R.string.onb_start), onStart, Modifier.fillMaxWidth())
    }) {
        Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.perm_sa_body), color = MecresTheme.colors.sub)
        SectionLabel(stringResource(R.string.perm_needed)); MecresCard { Rows(rows.needed) }
        SectionLabel(stringResource(R.string.perm_optional)); MecresCard { Rows(rows.optional) }
        if (rows.optional.first { it.id == PermId.BATTERY }.state == PermissionState.Ask) {
            Text(stringResource(R.string.perm_battery_hint), color = MecresTheme.colors.sub, style = MaterialTheme.typography.bodySmall)
        }
        if (rows.xiaomi.isNotEmpty()) {
            SectionLabel(stringResource(R.string.perm_xiaomi_group))
            MecresCard {
                Text(stringResource(R.string.perm_xiaomi_note), color = MecresTheme.colors.sub, style = MaterialTheme.typography.bodySmall)
                Rows(rows.xiaomi)
            }
        }
    }
    confirming?.let { id ->
        SelfConfirmDialog(id, onYes = { if (id == PermId.AUTOSTART) onAutostart(true) else onShortcuts(true); confirming = null },
            onOpenAgain = { act(id); confirming = null }, onNotYet = { confirming = null })
    }
}

@Composable
private fun texts(id: PermId): Pair<String, String> = when (id) {
    PermId.NOTIFICATIONS -> stringResource(R.string.perm_ask_notif) to stringResource(R.string.perm_ask_notif_why)
    PermId.OVERLAY -> stringResource(R.string.perm_overlay) to stringResource(R.string.perm_overlay_why)
    PermId.PHONE -> stringResource(R.string.perm_phone) to stringResource(R.string.perm_phone_why)
    PermId.BATTERY -> stringResource(R.string.perm_battery) to stringResource(R.string.perm_battery_why)
    PermId.AUTOSTART -> stringResource(R.string.perm_autostart) to stringResource(R.string.perm_autostart_why)
    PermId.SHORTCUTS -> stringResource(R.string.perm_shortcuts) to stringResource(R.string.perm_shortcuts_why)
}

/** "Did you turn on Autostart?" Android can't read these on Xiaomi phones, so the user says. */
@Composable
fun SelfConfirmDialog(id: PermId, onYes: () -> Unit, onOpenAgain: () -> Unit, onNotYet: () -> Unit) {
    val name = texts(id).first
    AlertDialog(
        onDismissRequest = onNotYet,
        title = { Text(stringResource(R.string.perm_selfconf_title, name)) },
        text = { Text(stringResource(if (id == PermId.AUTOSTART) R.string.perm_selfconf_body_autostart else R.string.perm_selfconf_body_shortcuts)) },
        confirmButton = { TextButton(onYes) { Text(stringResource(R.string.perm_selfconf_yes)) } },
        dismissButton = {
            Row {
                TextButton(onOpenAgain) { Text(stringResource(R.string.perm_selfconf_open_again)) }
                TextButton(onNotYet) { Text(stringResource(R.string.perm_selfconf_not_yet)) }
            }
        },
    )
}

