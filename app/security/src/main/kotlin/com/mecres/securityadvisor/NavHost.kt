package com.mecres.securityadvisor

import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.mecres.security.alerts.FixIntents
import com.mecres.security.data.AppSettings
import com.mecres.security.feature.apps.AppDetailScreen
import com.mecres.security.feature.apps.AppsScreen
import com.mecres.security.feature.apps.AppsViewModel
import com.mecres.security.feature.apps.SensorsScreen
import com.mecres.security.feature.apps.TrustResult
import com.mecres.security.feature.home.DeviceChecksScreen
import com.mecres.security.feature.home.FixItem
import com.mecres.security.feature.home.HomeScreen
import com.mecres.security.feature.home.HomeViewModel
import com.mecres.security.feature.identity.IdentityScreen
import com.mecres.security.feature.identity.IdentityViewModel
import com.mecres.security.feature.identity.LeakScreen
import com.mecres.security.feature.identity.PasswordSafetyScreen
import com.mecres.security.feature.identity.SafetyHelpScreen
import com.mecres.security.feature.onboarding.OnboardingScreen
import com.mecres.security.feature.onboarding.PermissionsStep
import com.mecres.security.feature.settings.ConsentSwitch
import com.mecres.security.feature.settings.ContactScreen
import com.mecres.security.feature.settings.CountriesScreen
import com.mecres.security.feature.settings.FeedbackScreen
import com.mecres.security.feature.settings.LanguageScreen
import com.mecres.security.feature.settings.PrivacyPolicyScreen
import com.mecres.security.feature.settings.PrivacyPromiseScreen
import com.mecres.security.feature.settings.SettingsScreen
import com.mecres.security.feature.settings.SettingsViewModel
import com.mecres.security.feature.settings.SupportScreen
import com.mecres.security.feature.settings.TicketScreen
import com.mecres.security.feature.settings.TicketsScreen
import com.mecres.security.feature.shield.AntivirusScreen
import com.mecres.security.feature.shield.AntivirusViewModel
import com.mecres.security.feature.shield.ScamShieldScreen
import com.mecres.security.feature.shield.ScamShieldViewModel
import com.mecres.security.identity.ChecklistProgress
import com.mecres.security.risk.FixAction
import com.mecres.security.feature.onboarding.OnboardingFlow
import com.mecres.security.model.FindingType
import com.mecres.security.resources.R
import com.mecres.security.risk.FixActions
import java.time.Year

/** One instance per activity (the top bar's Check now and Home share it). */
@Composable
inline fun <reified VM : androidx.lifecycle.ViewModel> activityViewModel(): VM =
    hiltViewModel(androidx.activity.compose.LocalActivity.current as androidx.activity.ComponentActivity)

@Composable
fun simCountry(): String? {
    val ctx = LocalContext.current
    return remember { ctx.getSystemService(TelephonyManager::class.java)?.simCountryIso?.uppercase()?.ifEmpty { null } }
}

@Composable
fun SecurityNavHost(nav: NavHostController, settings: AppSettings, twoPanes: Boolean) {
    val ctx = LocalContext.current
    val res = androidx.compose.ui.platform.LocalResources.current
    val sim = simCountry()
    // Coming back from a system fix screen rescans, so what was fixed clears.
    val returns: ReturnRescanViewModel = activityViewModel()
    LifecycleResumeEffect(returns) {
        returns.rescan.returned()
        onPauseOrDispose {}
    }
    NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.fillMaxSize()) {
        composable(Routes.HOME) {
            val vm: HomeViewModel = activityViewModel()
            val identity: IdentityViewModel = hiltViewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) {
                vm.checked.collect { r ->
                    val text = res.getString(if (r.firstScan) R.string.toast_first_check else R.string.toast_checked, r.appCount)
                    Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()
                }
            }
            LaunchedEffect(Unit) {
                vm.checkFailed.collect { Toast.makeText(ctx, res.getString(R.string.toast_check_failed), Toast.LENGTH_SHORT).show() }
            }
            LaunchedEffect(Unit) {
                vm.saveFailed.collect { Toast.makeText(ctx, res.getString(R.string.toast_save_failed), Toast.LENGTH_SHORT).show() }
            }
            LifecycleResumeEffect(vm) {
                vm.refresh()
                onPauseOrDispose {}
            }
            val home: @Composable () -> Unit = {
                state?.let { s ->
                    HomeScreen(
                        s,
                        onFix = { item ->
                            when (item) {
                                is FixItem.FromFinding -> {
                                    val f = item.finding
                                    val action = FixActions.primary(f.type)
                                    when {
                                        f.type.isAppFinding -> nav.navigate(Routes.appDetail(f.subject))
                                        // No system screen for this one (SIM change): our own help screen.
                                        action == FixAction.SAFETY_HELP -> nav.navigate(Routes.HELP)
                                        else -> if (FixIntents.launch(ctx, FixIntents.forAction(ctx, action, null))) returns.rescan.left(Rescan.Device)
                                    }
                                }
                                FixItem.FindMyDevice -> identity.toggle(ChecklistProgress.commonKey("fmd"), true)
                                FixItem.PasswordManager -> nav.navigate(Routes.PASSWORDS)
                            }
                        },
                        onApps = { nav.goTop(Routes.APPS) },
                        onCheckNow = { vm.checkNow() },
                        onSafetyHelp = { nav.navigate(Routes.HELP) },
                        onNotNow = { vm.notNow(it) },
                    )
                }
            }
            // Wide screens: Home beside the Apps list (two panes from 700dp).
            if (twoPanes) {
                val apps: AppsViewModel = hiltViewModel()
                val data by apps.data.collectAsStateWithLifecycle()
                Row {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { home() }
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        AppsScreen(data, { nav.navigate(Routes.appDetail(it)) }, { nav.navigate(Routes.SENSORS) })
                    }
                }
            } else home()
        }
        composable(Routes.APPS) {
            val vm: AppsViewModel = hiltViewModel()
            val data by vm.data.collectAsStateWithLifecycle()
            AppsScreen(data, { nav.navigate(Routes.appDetail(it)) }, { nav.navigate(Routes.SENSORS) })
        }
        composable(Routes.APP_DETAIL, arguments = listOf(navArgument("pkg") { type = NavType.StringType })) { e ->
            val vm: AppsViewModel = hiltViewModel()
            val data by vm.data.collectAsStateWithLifecycle()
            LaunchedEffect(vm) {
                vm.trustFailed.collect {
                    val text = if (it == TrustResult.NOT_SAVED) R.string.toast_save_failed else R.string.toast_check_failed
                    Toast.makeText(ctx, res.getString(text), Toast.LENGTH_SHORT).show()
                }
            }
            AppDetailScreen(
                e.arguments?.getString("pkg").orEmpty(), data, vm.trustedStores(),
                onTrust = { vm.trust(it) },
                onUntrust = { vm.untrust(it) },
                onLeftForFix = { returns.rescan.left(Rescan.App(it)) },
                onGone = { nav.popBackStack() },
            )
        }
        composable(Routes.SENSORS) {
            val vm: AppsViewModel = hiltViewModel()
            val data by vm.data.collectAsStateWithLifecycle()
            SensorsScreen(data) { nav.navigate(Routes.appDetail(it)) }
        }
        composable(Routes.DEVICES) {
            DeviceChecksScreen(hiltViewModel()) { action ->
                // "Install unknown apps" can change any app; the rest are device settings.
                returns.rescan.left(if (action == FixAction.UNKNOWN_SOURCES_FOR_APP) Rescan.Everything else Rescan.Device)
            }
        }
        composable(Routes.IDENTITY) {
            val vm: IdentityViewModel = hiltViewModel()
            val data by vm.data.collectAsStateWithLifecycle()
            IdentityScreen(vm, data, sim, { nav.navigate(Routes.PASSWORDS) }, { nav.navigate(Routes.LEAK) })
        }
        composable(Routes.PASSWORDS) {
            // Activity-scoped, so the save is not cancelled when this screen closes.
            val identity: IdentityViewModel = activityViewModel()
            PasswordSafetyScreen {
                identity.toggle(ChecklistProgress.commonKey("pm"), true)
                Toast.makeText(ctx, res.getString(R.string.pm_marked), Toast.LENGTH_SHORT).show()
                nav.popBackStack()
            }
        }
        composable(Routes.LEAK) { LeakScreen() }
        composable(Routes.HELP) {
            val vm: IdentityViewModel = hiltViewModel()
            SafetyHelpScreen(vm.catalogue, sim, settings.countries) { }
        }
        composable("${Routes.SCAM}?text={text}", arguments = listOf(navArgument("text") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
            val vm: ScamShieldViewModel = hiltViewModel()
            val ui by vm.result.collectAsStateWithLifecycle()
            val warn by vm.warnCalls.collectAsStateWithLifecycle()
            ScamShieldScreen(vm, ui, warn, e.arguments?.getString("text"))
        }
        composable(Routes.ANTIVIRUS) {
            val vm: AntivirusViewModel = hiltViewModel()
            val d by vm.data.collectAsStateWithLifecycle()
            AntivirusScreen(d, vm.ui(d)) { Toast.makeText(ctx, R.string.toast_opens_play, Toast.LENGTH_SHORT).show() }
        }
        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = hiltViewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            SettingsScreen(
                vm, s,
                onLanguage = { nav.navigate(Routes.LANGUAGE) }, onCountries = { nav.navigate(Routes.COUNTRIES) },
                onPermissions = { nav.navigate(Routes.PERMISSIONS) }, onPromise = { nav.navigate(Routes.PRIVACY) },
                onPolicy = { nav.navigate(Routes.POLICY) },
                onWelcomeAgain = { vm.update { it.copy(onboardingDone = false) } },
            )
        }
        composable(Routes.LANGUAGE) {
            val vm: SettingsViewModel = hiltViewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            LanguageScreen(s.language) { vm.setLanguage(it) }
        }
        composable(Routes.COUNTRIES) {
            val vm: SettingsViewModel = hiltViewModel()
            CountriesScreen(vm.catalogue, settings.countries, sim) { picked -> vm.update { it.copy(countries = picked) }; nav.popBackStack() }
        }
        composable(Routes.PERMISSIONS) {
            val vm: SettingsViewModel = hiltViewModel()
            PermissionsStep(settings.xiaomiAutostartConfirmed, settings.xiaomiShortcutsConfirmed,
                { on -> vm.update { it.copy(xiaomiAutostartConfirmed = on) } }, { on -> vm.update { it.copy(xiaomiShortcutsConfirmed = on) } }, fromSettings = true) { nav.popBackStack() }
        }
        composable(Routes.PRIVACY) { PrivacyPromiseScreen { nav.navigate(Routes.POLICY) } }
        composable(Routes.POLICY) {
            val vm: SettingsViewModel = hiltViewModel()
            PrivacyPolicyScreen(ConsentSwitch.isOn(settings.consent)) { vm.setSharing(it) }
        }
        composable(Routes.SUPPORT) {
            SupportScreen(BuildConfig.VERSION_NAME, Year.now().value, { nav.navigate(Routes.CONTACT) }, { nav.navigate(Routes.FEEDBACK) }, { nav.navigate(Routes.POLICY) }, { nav.navigate(Routes.TICKETS) })
        }
        composable(Routes.CONTACT) { ContactScreen(BuildConfig.VERSION_NAME) }
        composable(Routes.TICKETS) { TicketsScreen(BuildConfig.VERSION_NAME) { nav.navigate(Routes.TICKET) } }
        composable(Routes.TICKET) { TicketScreen(BuildConfig.VERSION_NAME) }
        composable(Routes.FEEDBACK) { FeedbackScreen(hiltViewModel()) { nav.popBackStack() } }
    }
}

/** Onboarding until it's done; its links (policy, support, language) open on top of it. */
@Composable
fun OnboardingHost() {
    val nav = androidx.navigation.compose.rememberNavController()
    val ctx = LocalContext.current
    val sim = simCountry()
    NavHost(nav, startDestination = Routes.ONBOARDING) {
        composable(Routes.ONBOARDING) {
            val vm: SettingsViewModel = hiltViewModel()
            val home: HomeViewModel = activityViewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            val initial = remember(s.countries) {
                s.countries.ifEmpty {
                    com.mecres.security.identity.CountrySelection.initial(sim, java.util.Locale.getDefault().country, vm.catalogue.countries.map { it.iso }).picked
                }
            }
            OnboardingScreen(
                catalogue = vm.catalogue, simIso = sim, initialCountries = initial,
                savedAutostart = s.xiaomiAutostartConfirmed, savedShortcuts = s.xiaomiShortcutsConfirmed,
                onLanguage = { nav.navigate(Routes.LANGUAGE) }, onSupport = { nav.navigate(Routes.SUPPORT) }, onPolicy = { nav.navigate(Routes.POLICY) },
            ) { r ->
                vm.update {
                    it.copy(
                        countries = r.countries, consent = OnboardingFlow.consentAtFinish(sim, r.consentChoice, it.consent),
                        xiaomiAutostartConfirmed = r.autostartConfirmed, xiaomiShortcutsConfirmed = r.shortcutsConfirmed, onboardingDone = true,
                    )
                }
                (ctx.applicationContext as SecurityAdvisorApp).scheduler.scheduleAll(java.time.ZonedDateTime.now())
                home.checkNow()
            }
        }
        composable(Routes.LANGUAGE) {
            val vm: SettingsViewModel = hiltViewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            LanguageScreen(s.language) { vm.setLanguage(it) }
        }
        composable(Routes.POLICY) {
            val vm: SettingsViewModel = hiltViewModel()
            val s by vm.settings.collectAsStateWithLifecycle()
            PrivacyPolicyScreen(ConsentSwitch.isOn(s.consent)) { vm.setSharing(it) }
        }
        composable(Routes.SUPPORT) {
            SupportScreen(BuildConfig.VERSION_NAME, Year.now().value, { nav.navigate(Routes.CONTACT) }, { nav.navigate(Routes.FEEDBACK) }, { nav.navigate(Routes.POLICY) }, { nav.navigate(Routes.TICKETS) })
        }
        composable(Routes.CONTACT) { ContactScreen(BuildConfig.VERSION_NAME) }
        composable(Routes.TICKETS) { TicketsScreen(BuildConfig.VERSION_NAME) { nav.navigate(Routes.TICKET) } }
        composable(Routes.TICKET) { TicketScreen(BuildConfig.VERSION_NAME) }
        composable(Routes.FEEDBACK) { FeedbackScreen(hiltViewModel()) { nav.popBackStack() } }
    }
}
