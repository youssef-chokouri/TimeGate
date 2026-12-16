package com.timegate.app.ui.nav

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.timegate.app.R
import com.timegate.app.feature.appdetail.AppDetailScreen
import com.timegate.app.feature.apps.AppsScreen
import com.timegate.app.feature.bedtime.BedtimeScreen
import com.timegate.app.feature.common.PACKAGE_ARG
import com.timegate.app.feature.dashboard.DashboardScreen
import com.timegate.app.feature.focus.FocusScreen
import com.timegate.app.feature.gateeditor.GateEditorScreen
import com.timegate.app.feature.group.GROUP_ARG
import com.timegate.app.feature.group.GroupEditScreen
import com.timegate.app.feature.group.GroupScreen
import com.timegate.app.feature.group.NEW_GROUP
import com.timegate.app.feature.help.HelpScreen
import com.timegate.app.feature.lock.Locked
import com.timegate.app.feature.onboarding.AutostartScreen
import com.timegate.app.feature.onboarding.GatesIntroScreen
import com.timegate.app.feature.onboarding.SetupScreen
import com.timegate.app.feature.onboarding.SetupViewModel
import com.timegate.app.feature.onboarding.WelcomeScreen
import com.timegate.app.feature.report.ReportScreen
import com.timegate.app.feature.settings.SettingsScreen
import com.timegate.app.ui.theme.Tg

private const val WELCOME = "welcome"
private const val GATES_INTRO = "gates_intro"
private const val SETUP = "setup"
private const val AUTOSTART = "autostart"
private const val DASHBOARD = "dashboard"
private const val APPS = "apps"
private const val FOCUS = "focus"
private const val SETTINGS = "settings"
private const val BEDTIME = "bedtime"
private const val DETAIL = "detail"
private const val EDIT = "edit"
private const val REPORT = "report"
private const val GROUP = "group"
private const val HELP = "help"
private const val GROUP_EDIT = "group_edit"

/** The bottom bar tabs: route, label, icon. */
private val TABS = listOf(
    Triple(DASHBOARD, R.string.nav_dashboard, R.drawable.ic_home),
    Triple(APPS, R.string.nav_apps, R.drawable.ic_apps),
    Triple(FOCUS, R.string.nav_focus, R.drawable.ic_moon),
    Triple(SETTINGS, R.string.nav_settings, R.drawable.ic_settings)
)

@Composable
fun TimeGateNavHost(openReport: Boolean = false, start: StartViewModel = hiltViewModel()) {
    val onboardingDone by start.onboardingDone.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize()) {
        // Nothing is drawn until the setting is read, so the wrong first screen never flashes.
        val done = onboardingDone ?: return@Surface
        val navController = rememberNavController()
        val route = navController.currentBackStackEntryAsState().value?.destination?.route
        // Tapping the weekly report notification lands on the report.
        LaunchedEffect(Unit) {
            if (openReport && done) navController.navigate(REPORT)
        }
        // Pages draw their own top bar under the status bar, so only the tab bar's space is taken here.
        Scaffold(
            bottomBar = { if (TABS.any { it.first == route }) Tabs(navController, route) },
            contentWindowInsets = WindowInsets(0)
        ) { padding ->
            NavHost(
                navController,
                startDestination = if (done) DASHBOARD else WELCOME,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding)
            ) {
                onboarding(navController)
                main(navController)
            }
        }
    }
}

@Composable
private fun Tabs(navController: NavHostController, current: String?) {
    NavigationBar(containerColor = Tg.colors.card) {
        TABS.forEach { (route, label, icon) ->
            NavigationBarItem(
                selected = route == current,
                onClick = {
                    navController.navigate(route) {
                        popUpTo(DASHBOARD)
                        launchSingleTop = true
                    }
                },
                icon = { Icon(painterResource(icon), contentDescription = null) },
                label = { Text(stringResource(label)) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

private fun NavGraphBuilder.onboarding(navController: NavHostController) {
    composable(WELCOME) { WelcomeScreen { navController.navigate(GATES_INTRO) } }
    composable(GATES_INTRO) { GatesIntroScreen { navController.navigate(SETUP) } }
    composable(SETUP) { Setup(navController) }
    composable(AUTOSTART) {
        AutostartScreen(hiltViewModel<SetupViewModel>().oem) { navController.popBackStack() }
    }
}

private fun NavGraphBuilder.main(navController: NavHostController) {
    val openApp: (String) -> Unit = { navController.navigate("$DETAIL/$it") }
    composable(DASHBOARD) { DashboardScreen(hiltViewModel(), openApp) }
    composable(APPS) { AppsScreen(hiltViewModel(), openApp) { navController.navigate(GROUP) } }
    composable(GROUP) {
        Locked {
            GroupScreen(hiltViewModel(), { navController.popBackStack() }) { index ->
                navController.navigate("$GROUP_EDIT/${index ?: NEW_GROUP}")
            }
        }
    }
    composable("$GROUP_EDIT/{$GROUP_ARG}") {
        Locked { GroupEditScreen(hiltViewModel()) { navController.popBackStack() } }
    }
    composable("$DETAIL/{$PACKAGE_ARG}") {
        AppDetailScreen(hiltViewModel(), { navController.popBackStack() }) { navController.navigate("$EDIT/$it") }
    }
    composable("$EDIT/{$PACKAGE_ARG}") {
        Locked { GateEditorScreen(hiltViewModel()) { navController.popBackStack() } }
    }
    composable(FOCUS) { Locked { FocusScreen(hiltViewModel()) { navController.navigate(BEDTIME) } } }
    composable(BEDTIME) { Locked { BedtimeScreen(hiltViewModel()) { navController.popBackStack() } } }
    composable(SETTINGS) {
        Locked {
            SettingsScreen(
                onSetupHealth = { navController.navigate(SETUP) },
                onReport = { navController.navigate(REPORT) },
                onHelp = { navController.navigate(HELP) }
            )
        }
    }
    composable(HELP) { HelpScreen { navController.popBackStack() } }
    composable(REPORT) { ReportScreen(hiltViewModel()) { navController.popBackStack() } }
}

@Composable
private fun Setup(navController: NavHostController) {
    val viewModel = hiltViewModel<SetupViewModel>()
    SetupScreen(
        viewModel = viewModel,
        firstRun = navController.previousBackStackEntry?.destination?.route == GATES_INTRO,
        onAutostart = { navController.navigate(AUTOSTART) },
        onDone = {
            viewModel.finish {
                // Opened from settings: go back. First start: the intro screens are dropped.
                if (!navController.popBackStack(SETTINGS, inclusive = false)) {
                    navController.navigate(DASHBOARD) { popUpTo(WELCOME) { inclusive = true } }
                }
            }
        }
    )
}
