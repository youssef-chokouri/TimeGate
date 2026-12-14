package com.timegate.app.feature.onboarding

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.timegate.app.R

@Composable
fun WelcomeScreen(onNext: () -> Unit) {
    SetupPage(stringResource(R.string.welcome_title)) {
        Text(stringResource(R.string.welcome_body))
        Button(onClick = onNext) { Text(stringResource(R.string.action_next)) }
    }
}

@Composable
fun GatesIntroScreen(onNext: () -> Unit) {
    SetupPage(stringResource(R.string.gates_intro_title)) {
        SetupCard(stringResource(R.string.intro_limit_title), stringResource(R.string.intro_limit_body))
        SetupCard(stringResource(R.string.intro_open_title), stringResource(R.string.intro_open_body))
        SetupCard(stringResource(R.string.intro_closed_title), stringResource(R.string.intro_closed_body))
        Button(onClick = onNext) { Text(stringResource(R.string.action_next)) }
    }
}
