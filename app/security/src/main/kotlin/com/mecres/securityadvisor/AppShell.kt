package com.mecres.securityadvisor

import android.widget.Toast
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.AdaptiveLayouts
import com.mecres.core.ui.NavKind
import com.mecres.security.data.AppSettings
import com.mecres.security.feature.settings.SettingsViewModel
import com.mecres.security.resources.R
import kotlinx.coroutines.launch

private data class Dest(val route: String, val label: Int, val icon: ImageVector)

private val destinations = listOf(
    Dest(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    Dest(Routes.APPS, R.string.nav_apps, Icons.Filled.Apps),
    Dest(Routes.IDENTITY, R.string.nav_identity, Icons.Filled.Badge),
    Dest(Routes.DEVICES, R.string.dev_title, Icons.Filled.PhoneAndroid),
    Dest(Routes.SENSORS, R.string.apps_sensors, Icons.Filled.Mic),
    Dest(Routes.SCAM, R.string.scam_title, Icons.Filled.Link),
    Dest(Routes.ANTIVIRUS, R.string.av_drawer, Icons.Filled.Shield),
    Dest(Routes.PASSWORDS, R.string.pm_title, Icons.Filled.Key),
    Dest(Routes.LEAK, R.string.leak_title, Icons.Filled.Search),
    Dest(Routes.HELP, R.string.get_help, Icons.AutoMirrored.Filled.Help),
    Dest(Routes.SETTINGS, R.string.common_settings, Icons.Filled.Settings),
    Dest(Routes.SUPPORT, R.string.common_help_support, Icons.Filled.Info),
).associateBy { it.route }

private val titles = mapOf(
    Routes.HOME to R.string.app_name, Routes.APPS to R.string.apps_title, Routes.IDENTITY to R.string.id_title,
    Routes.APP_DETAIL to R.string.detail_title, Routes.SENSORS to R.string.apps_sensors, Routes.DEVICES to R.string.dev_title,
    Routes.SCAM to R.string.scam_title, Routes.ANTIVIRUS to R.string.av_title, Routes.PASSWORDS to R.string.pm_title,
    Routes.LEAK to R.string.leak_title, Routes.HELP to R.string.get_help, Routes.SETTINGS to R.string.common_settings,
    Routes.LANGUAGE to R.string.set_language, Routes.COUNTRIES to R.string.cty_title, Routes.PRIVACY to R.string.promise_title,
    Routes.POLICY to R.string.pp_title, Routes.SUPPORT to R.string.common_help_support, Routes.CONTACT to R.string.common_contact_support,
    Routes.FEEDBACK to R.string.common_send_feedback, Routes.TICKETS to R.string.support_my_tickets, Routes.TICKET to R.string.support_ticket_title,
    Routes.PERMISSIONS to R.string.set_permissions,
)

fun NavHostController.goTop(route: String) = navigate(route) {
    popUpTo(Routes.HOME) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Adaptive shell (S10): bottom bar under 600dp, rail to 1199dp, permanent drawer from 1200dp. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(settings: AppSettings, start: StartTarget?, onStartHandled: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route?.substringBefore('?')
    val width = LocalConfiguration.current.screenWidthDp.toFloat()
    val layout = AdaptiveLayouts.forWidth(width)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(start, settings.onboardingDone) {
        if (start != null && settings.onboardingDone) {
            nav.handleStart(start)
            onStartHandled()
        }
    }

    if (!settings.onboardingDone) {
        OnboardingFrame { OnboardingHost() }
        return
    }

    val drawerContent: @Composable () -> Unit = {
        DrawerItems(route) { r -> scope.launch { drawerState.close() }; nav.goTop(r) }
    }
    val content: @Composable () -> Unit = {
        Scaffold(
            topBar = {
                TopBar(
                    title = stringResource(titles[route] ?: R.string.app_name),
                    topLevel = Routes.isTopLevel(route),
                    showMenuButton = layout.nav != NavKind.PERMANENT_DRAWER,
                    quietOn = settings.quietHoursEnabled,
                    onMenu = { scope.launch { drawerState.open() } },
                    onBack = { nav.popBackStack() },
                    onSettings = { nav.goTop(Routes.SETTINGS) },
                )
            },
            bottomBar = {
                if (layout.nav == NavKind.BOTTOM_BAR && Routes.isTopLevel(route)) {
                    NavigationBar(containerColor = MecresTheme.colors.nav) {
                        Routes.tabs.forEach { r ->
                            val d = destinations.getValue(r)
                            NavigationBarItem(route == r, { nav.goTop(r) }, { Icon(d.icon, null) }, label = { Text(stringResource(d.label)) })
                        }
                    }
                }
            },
            containerColor = MecresTheme.colors.bg,
        ) { pad ->
            Row(Modifier.fillMaxSize().padding(pad)) {
                if (layout.nav == NavKind.RAIL) {
                    NavigationRail(containerColor = MecresTheme.colors.nav) {
                        Routes.tabs.forEach { r ->
                            val d = destinations.getValue(r)
                            NavigationRailItem(route == r, { nav.goTop(r) }, { Icon(d.icon, null) }, label = { Text(stringResource(d.label)) })
                        }
                    }
                }
                Box(Modifier.weight(1f)) { SecurityNavHost(nav, settings, layout.twoPanes) }
            }
        }
    }
    if (layout.nav == NavKind.PERMANENT_DRAWER) {
        PermanentNavigationDrawer({ PermanentDrawerSheet(Modifier.width(300.dp), drawerContainerColor = MecresTheme.colors.menu) { drawerContent() } }) { content() }
    } else {
        ModalNavigationDrawer({ ModalDrawerSheet(drawerContainerColor = MecresTheme.colors.menu) { drawerContent() } }, drawerState = drawerState) { content() }
    }
}

/** Onboarding has no Scaffold: this gives it the theme's text colour (else black on dark) and keeps it clear of the system bars. */
@Composable
internal fun OnboardingFrame(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MecresTheme.colors.bg) {
        Box(Modifier.safeDrawingPadding()) { content() }
    }
}

private fun NavHostController.handleStart(t: StartTarget) {
    when (t) {
        is StartTarget.Share -> navigate("${Routes.SCAM}?text=${android.net.Uri.encode(t.text)}")
        StartTarget.Help -> navigate(Routes.HELP)
        is StartTarget.FindingTarget -> goTop(Routes.HOME)
    }
}

@Composable
private fun DrawerItems(current: String?, onGo: (String) -> Unit) {
    val c = MecresTheme.colors
    // Scrolls: in landscape or with large text the lower items would otherwise be unreachable.
    Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(Modifier.padding(start = 12.dp, top = 8.dp, bottom = 16.dp)) {
            androidx.compose.foundation.Image(painterResource(if (c.isDark) R.drawable.ic_mecres_symbol_dark else R.drawable.ic_mecres_symbol_light), null, Modifier.size(48.dp))
            Column(Modifier.padding(start = 12.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.common_by_mecres), color = c.sub, style = MaterialTheme.typography.bodySmall)
            }
        }
        Routes.drawer.forEach { r ->
            val d = destinations.getValue(r)
            NavigationDrawerItem(
                label = { Text(stringResource(d.label)) }, selected = current == r, onClick = { onGo(r) },
                icon = { Icon(d.icon, null, tint = c.pri) },
            )
        }
        HorizontalDivider(Modifier.padding(12.dp), color = c.line)
        Text(
            stringResource(R.string.common_version, BuildConfig.VERSION_NAME) + "\n" + stringResource(R.string.common_copyright, java.time.Year.now().value.toString()),
            Modifier.padding(horizontal = 16.dp), color = c.sub, style = MaterialTheme.typography.bodySmall,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    title: String, topLevel: Boolean, showMenuButton: Boolean, quietOn: Boolean,
    onMenu: () -> Unit, onBack: () -> Unit, onSettings: () -> Unit,
) {
    val ctx = LocalContext.current
    val settingsVm: SettingsViewModel = hiltViewModel()
    val home: com.mecres.security.feature.home.HomeViewModel = activityViewModel()
    var menu by remember { mutableStateOf(false) }
    TopAppBar(
        // Shrinks at large text sizes instead of dropping the end of the name.
        title = { Text(title, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 22.sp)) },
        navigationIcon = {
            if (topLevel && showMenuButton) IconButton(onMenu) { Icon(Icons.Filled.Menu, stringResource(R.string.sa_open_menu)) }
            else if (!topLevel) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back)) }
        },
        actions = {
            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.common_more_options)) }
            DropdownMenu(menu, { menu = false }, containerColor = MecresTheme.colors.menu) {
                DropdownMenuItem({ Text(stringResource(R.string.check_now)) }, { menu = false; home.checkNow() })
                DropdownMenuItem(
                    { Text(stringResource(R.string.menu_quiet)) },
                    {
                        menu = false
                        settingsVm.update { it.copy(quietHoursEnabled = !quietOn) }
                        Toast.makeText(ctx, if (!quietOn) R.string.toast_quiet_on else R.string.toast_quiet_off, Toast.LENGTH_SHORT).show()
                    },
                    trailingIcon = { Text(stringResource(if (quietOn) R.string.common_on else R.string.common_off), color = MecresTheme.colors.pri) },
                )
                DropdownMenuItem({ Text(stringResource(R.string.common_settings)) }, { menu = false; onSettings() })
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MecresTheme.colors.bg),
    )
}
