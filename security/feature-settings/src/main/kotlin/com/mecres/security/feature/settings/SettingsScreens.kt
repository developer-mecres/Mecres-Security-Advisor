package com.mecres.security.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.network.WorkerApi
import com.mecres.core.telemetry.TelemetryGate
import com.mecres.core.ui.AmberBox
import com.mecres.core.ui.CountryChecklist
import com.mecres.core.ui.CountryItem
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.NavRow
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.core.ui.SectionLabel
import com.mecres.core.ui.SwitchRow
import com.mecres.security.data.AppSettings
import com.mecres.security.data.SettingsRepository
import com.mecres.security.identity.CountrySelection
import com.mecres.security.identity.IdentityCatalogue
import com.mecres.security.integrity.IntegrityTokens
import com.mecres.security.integrity.PlayProtectRepository
import com.mecres.security.resources.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import javax.inject.Named

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val telemetry: TelemetryGate,
    val catalogue: IdentityCatalogue,
    private val worker: WorkerApi,
    private val tokens: IntegrityTokens,
    @Named("versionName") val versionName: String,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun update(change: (AppSettings) -> AppSettings) { viewModelScope.launch { repo.update(change) } }

    fun setLanguage(tag: String) {
        update { it.copy(language = tag) }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(LanguageRows.appCompatTags(tag)))
    }

    fun setSharing(on: Boolean) {
        val v = ConsentSwitch.of(on)
        update { it.copy(consent = v) }
        telemetry.setConsent(ConsentSwitch.toConsent(v))
    }

    /** Returns null on success, else the problem so the screen can say it. */
    fun setQuiet(start: Int, end: Int): QuietEdit.Problem? {
        val p = QuietEdit.check(start, end)
        if (p == null) update { it.copy(quietStart = start, quietEnd = end) }
        return p
    }

    /**
     * Offline or on a stalled network the answer is false within [FEEDBACK_TIMEOUT_MILLIS], so the
     * Send button never stays greyed out; the screen keeps the text so the user can send it again.
     */
    fun sendFeedback(mood: Int, text: String, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = kotlinx.coroutines.withTimeoutOrNull(FEEDBACK_TIMEOUT_MILLIS) {
                runCatching {
                    val body = Feedback.request(mood, text, versionName)
                    val token = tokens.token(PlayProtectRepository.sha256Hex(body.text + body.version))
                    worker.feedback(token, body)
                }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.isSuccess
            } ?: false
            done(ok)
        }
    }

    companion object {
        const val FEEDBACK_TIMEOUT_MILLIS = 30_000L
    }
}

@Composable
fun is24h(): Boolean = DateFormat.is24HourFormat(LocalContext.current)

@Composable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
private fun SetCard(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MecresTheme.colors.card, RoundedCornerShape(18.dp)).padding(vertical = 4.dp)) { content() }
}

/** Settings (prototype "settings"). */
@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    s: AppSettings,
    onLanguage: () -> Unit,
    onCountries: () -> Unit,
    onPermissions: () -> Unit,
    onPromise: () -> Unit,
    onPolicy: () -> Unit,
    onWelcomeAgain: () -> Unit,
) {
    val c = MecresTheme.colors
    val ctx = LocalContext.current
    val locale = appLocale()
    val h24 = is24h()
    var picking by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel(stringResource(R.string.set_appearance))
        SetCard {
            Text(stringResource(R.string.set_theme), Modifier.padding(start = 16.dp, top = 10.dp), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceCard(stringResource(R.string.set_theme_follow), stringResource(R.string.set_theme_follow_sub), s.theme == "follow", Modifier.weight(1f)) { vm.update { it.copy(theme = "follow") } }
                ChoiceCard(stringResource(R.string.set_theme_dark), stringResource(R.string.set_theme_dark_sub), s.theme == "dark", Modifier.weight(1f)) { vm.update { it.copy(theme = "dark") } }
                ChoiceCard(stringResource(R.string.set_theme_light), stringResource(R.string.set_theme_light_sub), s.theme == "light", Modifier.weight(1f)) { vm.update { it.copy(theme = "light") } }
            }
            Text(stringResource(R.string.set_display_size), Modifier.padding(start = 16.dp), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceCard(stringResource(R.string.set_comfortable), stringResource(R.string.set_comfortable_sub), s.density == "comfortable", Modifier.weight(1f)) { vm.update { it.copy(density = "comfortable") } }
                ChoiceCard(stringResource(R.string.set_compact), stringResource(R.string.set_compact_sub), s.density == "compact", Modifier.weight(1f)) { vm.update { it.copy(density = "compact") } }
            }
            val langName = if (s.language == LanguageRows.FOLLOW) stringResource(R.string.set_lang_follow) else com.mecres.core.l10n.AppLocales.byTag(s.language)?.nativeName ?: s.language
            NavRow(stringResource(R.string.set_language), langName, onLanguage, icon = Icons.Filled.Language)
        }
        SectionLabel(stringResource(R.string.set_countries))
        SetCard {
            val names = s.countries.map { Locale.Builder().setRegion(it).build().getDisplayCountry(locale) }
            NavRow(stringResource(R.string.set_where_live), names.joinToString(", "), onCountries)
        }
        SectionLabel(stringResource(R.string.set_alerts))
        SetCard {
            SwitchRow(stringResource(R.string.set_new_app), stringResource(R.string.set_new_app_sub), s.newAppWarnings, { on -> vm.update { it.copy(newAppWarnings = on) } })
            SwitchRow(stringResource(R.string.set_sim), stringResource(R.string.set_sim_sub), s.simAlerts, { on -> vm.update { it.copy(simAlerts = on) } })
            SwitchRow(stringResource(R.string.set_wifi), stringResource(R.string.set_wifi_sub), s.wifiWarnings, { on -> vm.update { it.copy(wifiWarnings = on) } })
            NavRow(stringResource(R.string.set_daily), stringResource(R.string.set_daily_sub, TimeText.format(s.dailyCheckMinute, h24, locale)), { picking = "daily" })
            NavRow(stringResource(R.string.set_permissions), null, onPermissions)
        }
        SectionLabel(stringResource(R.string.set_quiet))
        SetCard {
            SwitchRow(stringResource(R.string.set_quiet), stringResource(R.string.set_quiet_sub), s.quietHoursEnabled, { on -> vm.update { it.copy(quietHoursEnabled = on) } })
            if (s.quietHoursEnabled) {
                NavRow(stringResource(R.string.set_quiet_starts), TimeText.format(s.quietStart, h24, locale), { picking = "start" })
                NavRow(stringResource(R.string.set_quiet_ends), TimeText.format(s.quietEnd, h24, locale), { picking = "end" })
            }
        }
        SectionLabel(stringResource(R.string.set_privacy))
        SetCard {
            NavRow(stringResource(R.string.set_promise), stringResource(R.string.set_promise_sub), onPromise, icon = Icons.Filled.Lock)
            NavRow(stringResource(R.string.common_privacy_policy), null, onPolicy, icon = Icons.Filled.Info)
            SwitchRow(stringResource(R.string.set_share_data), stringResource(R.string.set_share_sa_sub), ConsentSwitch.isOn(s.consent), { on ->
                vm.setSharing(on)
                Toast.makeText(ctx, if (on) R.string.toast_share_on else R.string.toast_share_off, Toast.LENGTH_SHORT).show()
            })
        }
        SectionLabel(stringResource(R.string.set_about))
        SetCard {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.set_version_adfree, vm.versionName), color = c.sub, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onWelcomeAgain, Modifier.heightIn(min = 48.dp).padding(horizontal = 4.dp)) { Text(stringResource(R.string.set_welcome_again)) }
        }
    }
    when (picking) {
        "daily" -> TimeDialog(stringResource(R.string.set_daily_title), s.dailyCheckMinute, h24, { picking = null }) { m -> vm.update { it.copy(dailyCheckMinute = m) }; null }
        "start" -> TimeDialog(stringResource(R.string.set_quiet_start_title), s.quietStart, h24, { picking = null }) { m -> vm.setQuiet(m, s.quietEnd) }
        "end" -> TimeDialog(stringResource(R.string.set_quiet_end_title), s.quietEnd, h24, { picking = null }) { m -> vm.setQuiet(s.quietStart, m) }
    }
}

@Composable
private fun ChoiceCard(title: String, sub: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MecresTheme.colors
    Column(
        modifier.heightIn(min = 72.dp).background(c.card2, RoundedCornerShape(16.dp))
            .then(if (selected) Modifier.border(2.dp, c.pri, RoundedCornerShape(16.dp)) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(sub, color = c.sub, style = MaterialTheme.typography.bodySmall)
    }
}

/** Time picker; onPick returns a problem to show, or null to close. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, minute: Int, is24h: Boolean, onDismiss: () -> Unit, onPick: (Int) -> QuietEdit.Problem?) {
    val state = rememberTimePickerState(minute / 60, minute % 60, is24h)
    var problem by remember { mutableStateOf<QuietEdit.Problem?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimePicker(state)
                if (problem == QuietEdit.Problem.SAME_TIME) Text(stringResource(R.string.set_quiet_same_time), color = MecresTheme.colors.onAmber)
            }
        },
        confirmButton = { TextButton({ problem = onPick(state.hour * 60 + state.minute); if (problem == null) onDismiss() }) { Text(stringResource(R.string.common_save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

/** Countries (prototype "countries"), shared by Settings and onboarding. */
@Composable
fun CountriesScreen(catalogue: IdentityCatalogue, initial: List<String>, simIso: String?, buttonLabel: String? = null, onSave: (List<String>) -> Unit) {
    val locale = appLocale()
    var sel by rememberSaveable(initial) { mutableStateOf(initial) }
    var warn by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val items = catalogue.countries.map {
            val note = if (it.iso.equals(simIso, true)) stringResource(R.string.id_phone_region) else null
            CountryItem(it.iso, Locale.Builder().setRegion(it.iso).build().getDisplayCountry(locale), note)
        }.sortedBy { it.name }
        CountryChecklist(
            intro = stringResource(R.string.cty_pick, sel.size),
            warning = if (warn) stringResource(R.string.cty_max) else null,
            items = items, picked = sel,
            onToggle = { iso ->
                val t = CountrySelection(sel).toggle(iso)
                warn = t.refusedOverLimit
                sel = t.selection.picked
            },
        )
        PrimaryButton(buttonLabel ?: stringResource(R.string.common_save), { onSave(sel) }, Modifier.fillMaxWidth(), enabled = sel.isNotEmpty())
    }
}

/** Language (prototype "language"). */
@Composable
fun LanguageScreen(selected: String, onPick: (String) -> Unit) {
    val c = MecresTheme.colors
    val rows = LanguageRows.build(selected, appLocale())
    val phone = android.content.res.Resources.getSystem().configuration.locales[0]
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.set_lang_note), color = c.sub)
        rows.forEach { r ->
            val top = if (r.tag == LanguageRows.FOLLOW) stringResource(R.string.set_lang_follow) else r.nativeName
            val under = if (r.tag == LanguageRows.FOLLOW) stringResource(R.string.set_lang_follow_sub, phone.getDisplayName(phone)) else r.localName
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .background(if (r.selected) c.cont else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(12.dp))
                    .selectable(r.selected, role = Role.RadioButton) { onPick(r.tag) }.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(top, style = MaterialTheme.typography.titleSmall)
                    Text(under, color = c.sub, style = MaterialTheme.typography.bodySmall)
                }
                if (r.selected) Icon(Icons.Filled.Check, null, tint = c.pri)
            }
        }
    }
}

/** Privacy promise (prototype "privacy"). */
@Composable
fun PrivacyPromiseScreen(onPolicy: () -> Unit) {
    val c = MecresTheme.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_shield_mark), null, Modifier.size(96.dp))
        }
        Text(stringResource(R.string.set_promise_sub), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.promise_exceptions))
        MecresCard {
            PromiseRow(Icons.Filled.Shield, stringResource(R.string.promise_pp), stringResource(R.string.promise_pp_body))
            PromiseRow(Icons.Filled.BugReport, stringResource(R.string.promise_crash), stringResource(R.string.promise_crash_body))
            PromiseRow(Icons.Filled.GridView, stringResource(R.string.promise_usage), stringResource(R.string.promise_usage_body))
        }
        SecondaryButton(stringResource(R.string.promise_read_policy), onPolicy, Modifier.fillMaxWidth(), icon = Icons.Filled.Info)
        Text(stringResource(R.string.common_no_ads_title), color = c.sub)
    }
}

@Composable
private fun PromiseRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = MecresTheme.colors.pri)
        Column { Text(title, style = MaterialTheme.typography.titleSmall); Text(body, color = MecresTheme.colors.sub, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Privacy policy (prototype "policy"): two tabs. The legal tab stays English until a lawyer approves it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyPolicyScreen(sharing: Boolean, onSharing: (Boolean) -> Unit) {
    val c = MecresTheme.colors
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TabRow(tab, containerColor = c.card) {
            Tab(tab == 0, { tab = 0 }, Modifier.heightIn(min = 48.dp), text = { Text(stringResource(R.string.pp_simple_tab)) })
            Tab(tab == 1, { tab = 1 }, Modifier.heightIn(min = 48.dp), text = { Text(stringResource(R.string.pp_legal_tab)) })
        }
        if (tab == 0) {
            MecresCard {
                Text(stringResource(R.string.pp_sa_only_this), style = MaterialTheme.typography.titleMedium)
                Numbered("1", stringResource(R.string.pp_features_used), stringResource(R.string.pp_sa_usage_note))
                Numbered("2", stringResource(R.string.pp_crashes), stringResource(R.string.pp_sa_crash_note))
                Text(stringResource(R.string.pp_sa_only_improve))
                // Whole row toggles (48dp target), not just the 32dp switch.
                SwitchRow(stringResource(R.string.set_share_data), stringResource(R.string.pp_sa_default_on), sharing, onSharing)
                Numbered("3", stringResource(R.string.pp_sa_pp), stringResource(R.string.pp_sa_pp_body))
            }
            MecresCard {
                Text(stringResource(R.string.pp_sa_never), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.pp_sa_name, R.string.pp_sa_email, R.string.pp_sa_phone, R.string.pp_sa_apps, R.string.pp_sa_messages).forEach {
                        Text(stringResource(it), Modifier.background(c.card2, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Text(stringResource(R.string.pp_sa_questions), color = c.sub, style = MaterialTheme.typography.bodySmall)
        } else {
            AmberBox(stringResource(R.string.pp_legal_draft_title) + ". " + stringResource(R.string.pp_legal_draft_body))
            listOf(
                R.string.legal_s1_title to R.string.legal_s1_body, R.string.legal_s2_title to R.string.legal_s2_body,
                R.string.legal_s3_title to R.string.legal_s3_body, R.string.legal_s4_title to R.string.legal_s4_body,
                R.string.legal_s5_title to R.string.legal_s5_body, R.string.legal_s6_title to R.string.legal_s6_body,
            ).forEach { (h, b) ->
                Text(stringResource(h), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(b), color = c.sub)
            }
            Text(stringResource(R.string.legal_last_updated), color = c.sub, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Numbered(n: String, title: String, sub: String) {
    val c = MecresTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).background(c.cont, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Text(n, color = c.onCont) }
        Column { Text(title, style = MaterialTheme.typography.titleSmall); Text(sub, color = c.sub, style = MaterialTheme.typography.bodySmall) }
    }
}

/** Help and support (prototype "support"). */
@Composable
fun SupportScreen(version: String, year: Int, onContact: () -> Unit, onFeedback: () -> Unit, onPolicy: () -> Unit) {
    val c = MecresTheme.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MecresCard {
            NavRow(stringResource(R.string.common_contact_support), stringResource(R.string.sup_sa_contact_sub), onContact, icon = Icons.Filled.Call)
            NavRow(stringResource(R.string.common_send_feedback), stringResource(R.string.sup_feedback_sub), onFeedback, icon = Icons.AutoMirrored.Filled.Message)
            NavRow(stringResource(R.string.common_privacy_policy), stringResource(R.string.sup_sa_what_send), onPolicy, icon = Icons.Filled.Lock)
        }
        SectionLabel(stringResource(R.string.sup_sa_common))
        listOf(R.string.faq_q1 to R.string.faq_a1, R.string.faq_q2 to R.string.faq_a2, R.string.faq_q3 to R.string.faq_a3).forEach { (q, a) ->
            MecresCard { Text(stringResource(q), style = MaterialTheme.typography.titleSmall); Text(stringResource(a), color = c.sub) }
        }
        MecresLogo(c.isDark, Modifier.padding(top = 12.dp).width(140.dp).align(Alignment.CenterHorizontally))
        Text(
            stringResource(R.string.common_version, version) + " · " + stringResource(R.string.common_copyright, year.toString()),
            Modifier.fillMaxWidth().padding(top = 8.dp), color = c.sub, style = MaterialTheme.typography.bodySmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Contact support (prototype "contact"): opens the user's mail app; nothing is sent by us. */
@Composable
fun ContactScreen(version: String) {
    val ctx = LocalContext.current
    val topics = listOf(R.string.contact_sa_t1, R.string.contact_sa_t2, R.string.contact_sa_t3, R.string.contact_sa_t4).map { stringResource(it) }
    var topic by rememberSaveable { mutableStateOf(-1) }
    var text by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.contact_sa_intro), color = MecresTheme.colors.sub)
        Text(stringResource(R.string.contact_sa_about), style = MaterialTheme.typography.titleSmall)
        com.mecres.core.ui.ChoiceChips(topics, topic, { topic = it })
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp), label = { Text(stringResource(R.string.sup_describe_problem)) })
        SwitchRow(stringResource(R.string.contact_sa_include), stringResource(R.string.contact_sa_include_sub), details, { details = it })
        PrimaryButton(stringResource(R.string.sup_send_to_support), {
            val e = SupportEmail.build(topics.getOrElse(topic) { topics.last() }, text, details, DeviceInfo(Build.VERSION.RELEASE, "${Build.MANUFACTURER} ${Build.MODEL}", version))
            val i = Intent(Intent.ACTION_SENDTO, Uri.parse(SupportEmail.mailto()))
                .putExtra(Intent.EXTRA_SUBJECT, e.subject).putExtra(Intent.EXTRA_TEXT, e.body)
            runCatching { ctx.startActivity(i) }
        }, Modifier.fillMaxWidth(), enabled = text.isNotBlank())
    }
}

/** Send feedback (prototype "feedback"). */
@Composable
fun FeedbackScreen(vm: SettingsViewModel, onSent: () -> Unit) {
    val ctx = LocalContext.current
    val moods = listOf(R.string.fb_sa_good, R.string.fb_sa_okay, R.string.fb_sa_bad).map { stringResource(it) }
    var mood by rememberSaveable { mutableStateOf(-1) }
    var text by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.fb_sa_how), style = MaterialTheme.typography.titleSmall)
        com.mecres.core.ui.ChoiceChips(moods, mood, { mood = it })
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp), placeholder = { Text(stringResource(R.string.fb_sa_hint)) }, label = { Text(stringResource(R.string.sup_your_feedback)) })
        Text(stringResource(R.string.fb_sa_note), color = MecresTheme.colors.sub, style = MaterialTheme.typography.bodySmall)
        PrimaryButton(stringResource(R.string.common_send_feedback), {
            sending = true
            vm.sendFeedback(mood, text) { ok ->
                sending = false
                Toast.makeText(ctx, if (ok) R.string.toast_feedback_sent else R.string.toast_feedback_failed, Toast.LENGTH_LONG).show()
                if (ok) onSent()
            }
        }, Modifier.fillMaxWidth(), enabled = !sending && Feedback.canSend(mood, text))
    }
}

/** The Mecres logo (symbol + MECRES wordmark): the light or dark version from branding/, to match the theme. */
@Composable
private fun MecresLogo(dark: Boolean, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(if (dark) R.drawable.ic_mecres_logo_dark else R.drawable.ic_mecres_logo_light),
        null, modifier.aspectRatio(187.67f / 72f),
    )
}
