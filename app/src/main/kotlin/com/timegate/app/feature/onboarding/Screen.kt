package com.timegate.app.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg

/** Number of first-start pages: welcome, gates intro, setup. */
private const val PAGES = 3

/**
 * A setup page: scrolling [content] under an optional big [title], and a fixed [bottom] area with page dots
 * (first start only: [page] is 0 to 2) above the buttons.
 */
@Composable
internal fun SetupPage(
    title: String?,
    page: Int?,
    bottom: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (page != null) Dots(page)
            bottom()
        }
    }
}

@Composable
private fun Dots(page: Int) {
    Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(PAGES) { index ->
            val on = index == page
            Box(
                Modifier
                    .height(8.dp)
                    .width(if (on) 22.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else Tg.colors.track)
            )
        }
    }
}

/** The full-width main button of a setup page. */
@Composable
internal fun WideButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(text) }
}

/** A card with a colored icon, a title and a short explanation. */
@Composable
internal fun IntroCard(icon: Int, tone: Tone, title: String, body: String) {
    TgCard {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(icon, tone, 44.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = Tg.colors.muted)
            }
        }
    }
}

/** A round number badge, for numbered steps. */
@Composable
internal fun StepNumber(number: Int) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "$number",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
