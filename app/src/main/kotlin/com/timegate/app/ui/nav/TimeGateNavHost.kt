package com.timegate.app.ui.nav

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.timegate.app.R
import com.timegate.app.feature.onboarding.AutostartScreen
import com.timegate.app.feature.onboarding.GatesIntroScreen
import com.timegate.app.feature.onboarding.SetupScreen
import com.timegate.app.feature.onboarding.SetupViewModel
import com.timegate.app.feature.onboarding.WelcomeScreen

private const val WELCOME = "welcome"
private const val GATES_INTRO = "gates_intro"
private const val SETUP = "setup"
private const val AUTOSTART = "autostart"
private const val DASHBOARD = "dashboard"

@Composable
fun TimeGateNavHost(start: StartViewModel = hiltViewModel()) {
    val onboardingDone by start.onboardingDone.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize()) {
        // Nothing is drawn until the setting is read, so the wrong first screen never flashes.
        val done = onboardingDone ?: return@Surface
        val navController = rememberNavController()
        NavHost(navController, startDestination = if (done) DASHBOARD else WELCOME) {
            composable(WELCOME) { WelcomeScreen { navController.navigate(GATES_INTRO) } }
            composable(GATES_INTRO) { GatesIntroScreen { navController.navigate(SETUP) } }
            composable(SETUP) { Setup(navController) }
            composable(AUTOSTART) {
                AutostartScreen(hiltViewModel<SetupViewModel>().oem) { navController.popBackStack() }
            }
            composable(DASHBOARD) { DashboardPlaceholder { navController.navigate(SETUP) } }
        }
    }
}

@Composable
private fun Setup(navController: NavHostController) {
    val viewModel = hiltViewModel<SetupViewModel>()
    SetupScreen(
        viewModel = viewModel,
        onAutostart = { navController.navigate(AUTOSTART) },
        onDone = {
            viewModel.finish {
                // Opened from the dashboard: go back. First start: the intro screens are dropped.
                if (!navController.popBackStack(DASHBOARD, inclusive = false)) {
                    navController.navigate(DASHBOARD) { popUpTo(WELCOME) { inclusive = true } }
                }
            }
        }
    )
}

/** Replaced by the real dashboard in Phase 5. */
@Composable
private fun DashboardPlaceholder(onSetupHealth: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.app_name))
        Button(onClick = onSetupHealth) { Text(stringResource(R.string.action_setup_health)) }
    }
}
