package com.mecres.security.feature.identity

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.l10n.Bidi
import com.mecres.core.ui.AmberBox
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.PinnedActionColumn
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.security.alerts.FixIntents
import com.mecres.security.data.ChecklistRepository
import com.mecres.security.data.RoomSnapshotStore
import com.mecres.security.data.SettingsRepository
import com.mecres.security.identity.CountrySearch
import com.mecres.security.identity.Dial
import com.mecres.security.identity.IdentityCatalogue
import com.mecres.security.passwords.PasswordManagerDetector
import com.mecres.security.resources.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class IdentityData(val countries: List<String>, val done: Set<String>, val passwordManagerFound: Boolean)

@HiltViewModel
class IdentityViewModel @Inject constructor(
    val catalogue: IdentityCatalogue,
    private val checklist: ChecklistRepository,
    settings: SettingsRepository,
    snapshots: RoomSnapshotStore,
    detector: PasswordManagerDetector,
) : ViewModel() {
    val data: StateFlow<IdentityData> = combine(settings.settings, checklist.observe(), snapshots.observe().map { a -> detector.detect(a.map { it.packageName }.toSet()).isNotEmpty() }) { s, d, pm ->
        IdentityData(s.countries, d, pm)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdentityData(emptyList(), emptySet(), false))

    fun toggle(key: String, done: Boolean) { viewModelScope.launch { checklist.setDone(key, done) } }
}

/** Country name in the current app language (translations README, note 3). */
@Composable
fun countryName(iso: String): String {
    val locale = LocalConfiguration.current.locales[0]
    return Locale.Builder().setRegion(iso).build().getDisplayCountry(locale).ifEmpty { CountrySearch.englishNames[iso] ?: iso }
}

@SuppressLint("DiscouragedApi")
@Composable
fun stringByKey(key: String, vararg args: Any): String {
    val res = LocalResources.current
    val pkg = LocalContext.current.packageName
    val id = remember(key, res) { res.getIdentifier(key, "string", pkg) }
    return if (id == 0) key else res.getString(id, *args)
}

/** Identity tab (prototype "identity"). */
@Composable
fun IdentityScreen(vm: IdentityViewModel, data: IdentityData, simIso: String?, onPasswordSafety: () -> Unit, onLeak: () -> Unit) {
    val c = MecresTheme.colors
    val start = data.countries.firstOrNull() ?: simIso ?: "IN"
    // Keyed on start: the saved countries arrive after the first frame.
    var iso by rememberSaveable(start) { mutableStateOf(start) }
    var picker by rememberSaveable { mutableStateOf(false) }
    val list = remember(iso, data) { IdentityPresenter.items(vm.catalogue, iso, data.done, data.passwordManagerFound) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CountryButton(
            if (iso.equals(simIso, true)) stringResource(R.string.id_country_region) else stringResource(R.string.id_country),
            countryName(iso), { picker = true },
        )
        MecresCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.id_done_of, list.done, list.total), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.id_tap_done), color = c.sub, style = MaterialTheme.typography.bodySmall)
            }
            LinearProgressIndicator(progress = { if (list.total == 0) 0f else list.done.toFloat() / list.total }, modifier = Modifier.fillMaxWidth())
        }
        list.items.forEach { item ->
            val sub = when {
                item.done -> stringResource(R.string.id_done)
                item.opensPasswordSafety -> stringResource(R.string.id_pm_none)
                item.bodyKey != null -> stringByKey(item.bodyKey)
                else -> stringResource(R.string.id_show_how)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).background(c.card, RoundedCornerShape(18.dp))
                    .clickable(role = Role.Checkbox) { if (item.opensPasswordSafety) onPasswordSafety() else vm.toggle(item.key, !item.done) }
                    .semantics { stateDescription = sub }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(24.dp).background(if (item.done) c.pri else c.card2, CircleShape), contentAlignment = Alignment.Center) {
                    if (item.done) Icon(Icons.Filled.Check, null, tint = c.onPri, modifier = Modifier.size(16.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringByKey(item.titleKey), style = MaterialTheme.typography.titleSmall)
                    Text(sub, color = if (item.opensPasswordSafety) c.pri else c.sub, style = MaterialTheme.typography.bodySmall)
                    item.source?.let { Text(stringResource(R.string.id_source, it), color = c.sub, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
        if (list.noStepNote) AmberBox(stringResource(R.string.id_no_step, countryName(iso)))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).background(c.card, RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onLeak).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Search, null, tint = c.pri)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.id_leak_q), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.id_leak_free), color = c.sub, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.sub)
        }
    }
    if (picker) {
        CountrySheet(
            title = stringResource(R.string.id_show_steps), countries = vm.catalogue.countries.map { it.iso },
            simIso = simIso, livesIn = data.countries, onPick = { iso = it; picker = false }, onDismiss = { picker = false },
        )
    }
}

@Composable
fun CountryButton(caption: String, name: String, onClick: () -> Unit) {
    val c = MecresTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).background(c.card, RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.Language, null, tint = c.pri)
        Column(Modifier.weight(1f)) {
            Text(caption, color = c.sub, style = MaterialTheme.typography.labelMedium)
            Text(name, style = MaterialTheme.typography.titleMedium)
        }
        Icon(Icons.Filled.ArrowDropDown, null)
    }
}

/** Searchable country sheet; the phone's region and the countries you live in are marked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountrySheet(title: String, countries: List<String>, simIso: String?, livesIn: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val c = MecresTheme.colors
    var q by remember { mutableStateOf("") }
    val names = countries.associateWith { countryName(it) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.dialog) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.id_search_countries)) }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true)
            LazyColumn {
                items(countries.filter { names.getValue(it).contains(q.trim(), ignoreCase = true) }) { iso ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { onPick(iso) }.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(names.getValue(iso), style = MaterialTheme.typography.bodyLarge)
                        val note = when {
                            iso.equals(simIso, true) -> stringResource(R.string.id_phone_region)
                            iso in livesIn -> stringResource(R.string.id_where_live)
                            else -> null
                        }
                        if (note != null) Text(note, color = c.sub, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** Password safety interview (prototype "pm"). No password entry anywhere. */
@Composable
fun PasswordSafetyScreen(onDone: () -> Unit) {
    val c = MecresTheme.colors
    var a by rememberSaveable { mutableStateOf(listOf(-1, -1, -1)) }
    val qs = listOf(
        R.string.pm_q1 to listOf(R.string.pm_a1_1, R.string.pm_a1_2, R.string.pm_a1_3),
        R.string.pm_q2 to listOf(R.string.pm_a2_1, R.string.pm_a2_2, R.string.pm_a2_3),
        R.string.pm_q3 to listOf(R.string.pm_a3_1, R.string.pm_a3_2, R.string.pm_a3_3),
    )
    val rec = PasswordInterview.recommend(a)
    val actions: @Composable ColumnScope.() -> Unit = {
        if (rec != null) PrimaryButton(stringResource(R.string.pm_set_up), onDone, Modifier.fillMaxWidth())
    }
    PinnedActionColumn(MecresTheme.sizes.pad, 14.dp, actions) {
        Text(stringResource(R.string.pm_none_found), color = c.sub)
        qs.forEachIndexed { qi, (q, opts) ->
            Text(stringResource(q), style = MaterialTheme.typography.titleSmall)
            com.mecres.core.ui.ChoiceChips(opts.map { stringResource(it) }, a[qi], { sel -> a = a.toMutableList().also { it[qi] = sel } })
        }
        if (rec != null) {
            MecresCard {
                Text(stringResource(R.string.pm_our_suggestion), color = c.label, style = MaterialTheme.typography.labelLarge)
                val google = rec == com.mecres.security.passwords.Recommendation.GooglePasswordManager
                Text(stringResource(if (google) R.string.pm_google_title else R.string.pm_other_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(if (google) R.string.pm_google_why else R.string.pm_other_why), color = c.sub)
                if (google) {
                    Column(Modifier.fillMaxWidth().background(c.amberCont, RoundedCornerShape(16.dp)).padding(14.dp)) {
                        Text(stringResource(R.string.pm_encrypt_title), color = c.onAmber, style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.pm_encrypt_body), color = c.onAmber)
                    }
                } else {
                    com.mecres.security.passwords.PasswordAdvisor.crossPlatformChoices.forEach { Text(it, style = MaterialTheme.typography.titleSmall) }
                }
            }
        }
    }
}

object PasswordInterview {
    fun recommend(answers: List<Int>) = com.mecres.security.passwords.PasswordAdvisor.recommendOrNull(
        com.mecres.security.passwords.Devices.entries.getOrNull(answers[0]),
        com.mecres.security.passwords.OtherDevices.entries.getOrNull(answers[1]),
        com.mecres.security.passwords.Browsers.entries.getOrNull(answers[2]),
    )
}

/** Data leak check (prototype "leak"): a plain link to haveibeenpwned.com in the browser. */
@Composable
fun LeakScreen() {
    val context = LocalContext.current
    val noBrowser = stringResource(R.string.toast_no_browser)
    val c = MecresTheme.colors
    val actions: @Composable ColumnScope.() -> Unit = {
        PrimaryButton(stringResource(R.string.leak_open), {
            if (!FixIntents.launchBrowser(context, HIBP_URL)) {
                android.widget.Toast.makeText(context, noBrowser, android.widget.Toast.LENGTH_LONG).show()
            }
        }, Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.OpenInNew)
    }
    PinnedActionColumn(MecresTheme.sizes.pad, 14.dp, actions, horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_shield_mark), null, Modifier.size(96.dp))
        Text(stringResource(R.string.id_leak_q), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.leak_body), color = c.sub)
        Text(stringResource(R.string.leak_browser_note), color = c.sub, style = MaterialTheme.typography.bodySmall)
        MecresCard {
            Text(stringResource(R.string.leak_if), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.leak_step1)); Text(stringResource(R.string.leak_step2)); Text(stringResource(R.string.leak_step3))
        }
    }
}

const val HIBP_URL = "https://haveibeenpwned.com"

/** Get safety help (prototype "help"): next steps and helplines; Call only opens the dialer. */
@Composable
fun SafetyHelpScreen(catalogue: IdentityCatalogue, simIso: String?, livesIn: List<String>, onOpened: (String) -> Unit) {
    val context = LocalContext.current
    val c = MecresTheme.colors
    var iso by rememberSaveable { mutableStateOf(simIso?.uppercase()?.takeIf { catalogue.country(it) != null } ?: livesIn.firstOrNull() ?: "IN") }
    var picker by rememberSaveable { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(iso) { onOpened(iso) }
    val help = catalogue.help(iso)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.help_intro), color = c.sub)
        CountryButton(if (iso.equals(simIso, true)) stringResource(R.string.help_from_sim) else stringResource(R.string.id_country), countryName(iso)) { picker = true }
        Text(stringResource(R.string.help_do_now), color = c.label, style = MaterialTheme.typography.labelLarge)
        help.stepKeys.forEachIndexed { i, k ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.size(28.dp).background(c.cont, CircleShape), contentAlignment = Alignment.Center) { Text("${i + 1}", color = c.onCont) }
                Text(stringByKey(k), Modifier.weight(1f))
            }
        }
        if (help.helplines.isEmpty()) {
            AmberBox(stringResource(R.string.help_no_line))
        }
        help.helplines.forEach { line ->
            MecresCard {
                Text(stringByKey(line.nameKey), style = MaterialTheme.typography.titleSmall)
                line.number?.let { n ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(Bidi.ltr(n), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        PrimaryButton(stringResource(R.string.help_call), { FixIntents.launch(context, FixIntents.dial(Dial.uri(n))) }, icon = Icons.Filled.Call)
                    }
                }
                line.webKey?.let { Text(stringByKey(it), color = c.sub) }
                line.url?.let { u -> SecondaryButton(stringResource(R.string.help_open_web), { FixIntents.launch(context, FixIntents.browser(u)) }, icon = Icons.AutoMirrored.Filled.OpenInNew) }
            }
        }
    }
    if (picker) {
        CountrySheet(stringResource(R.string.help_show_for), catalogue.countries.map { it.iso }, simIso, livesIn, { iso = it; picker = false }, { picker = false })
    }
}
