package com.timegate.app.feature.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg

private const val GLOW_ALPHA = 0.35f

@Composable
fun WelcomeScreen(onNext: () -> Unit) {
    SetupPage(
        title = null,
        page = 0,
        bottom = { WideButton(stringResource(R.string.action_get_started), onClick = onNext) }
    ) {
        val glow = MaterialTheme.colorScheme.primary.copy(alpha = GLOW_ALPHA)
        Box(
            Modifier
                .padding(top = 48.dp)
                .size(180.dp)
                .background(Brush.radialGradient(listOf(glow, Color.Transparent))),
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(R.drawable.logo_mark), contentDescription = null, Modifier.size(84.dp))
        }
        Text(
            stringResource(R.string.welcome_title),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(stringResource(R.string.welcome_body), style = MaterialTheme.typography.bodyLarge, color = Tg.colors.muted)
    }
}

@Composable
fun GatesIntroScreen(onNext: () -> Unit) {
    SetupPage(
        title = stringResource(R.string.gates_intro_title),
        page = 1,
        bottom = { WideButton(stringResource(R.string.action_next), onClick = onNext) }
    ) {
        IntroCard(
            R.drawable.ic_hourglass,
            Tone.PRIMARY,
            stringResource(R.string.intro_limit_title),
            stringResource(R.string.intro_limit_body)
        )
        IntroCard(
            R.drawable.ic_lock_open,
            Tone.OPEN,
            stringResource(R.string.intro_open_title),
            stringResource(R.string.intro_open_body)
        )
        IntroCard(
            R.drawable.ic_lock,
            Tone.CLOSED,
            stringResource(R.string.intro_closed_title),
            stringResource(R.string.intro_closed_body)
        )
    }
}
