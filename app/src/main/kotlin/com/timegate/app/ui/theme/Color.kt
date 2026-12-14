package com.timegate.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colors Material has no role for. open = green (open, free, done), closed = red, warn = amber. */
@Immutable
data class TgColors(
    val card: Color,
    val card2: Color,
    val muted: Color,
    val track: Color,
    val divider: Color,
    val primaryLight: Color,
    val open: Color,
    val openBg: Color,
    val closed: Color,
    val closedBg: Color,
    val warn: Color,
    val warnBg: Color
)

internal val DarkTg = TgColors(
    card = Color(0xFF1A1F29),
    card2 = Color(0xFF222837),
    muted = Color(0xFF8B93A3),
    track = Color(0xFF2A3140),
    divider = Color(0xFF252B36),
    primaryLight = Color(0xFFB9AEFF),
    open = Color(0xFF34D399),
    openBg = Color(0xFF123329),
    closed = Color(0xFFFF7A7A),
    closedBg = Color(0xFF3A1E24),
    warn = Color(0xFFFBBF24),
    warnBg = Color(0xFF3A2F12)
)

internal val LightTg = TgColors(
    card = Color(0xFFFFFFFF),
    card2 = Color(0xFFECEEF3),
    muted = Color(0xFF6B7280),
    track = Color(0xFFE3E6EE),
    divider = Color(0xFFEEF0F3),
    primaryLight = Color(0xFF5B48D6),
    open = Color(0xFF0F9D6E),
    openBg = Color(0xFFE3F6EE),
    closed = Color(0xFFD93636),
    closedBg = Color(0xFFFDECEC),
    warn = Color(0xFFB7791F),
    warnBg = Color(0xFFFDF3DC)
)

private val DarkBackground = Color(0xFF0E1117)
private val DarkText = Color(0xFFF1F3F7)
private val DarkPrimary = Color(0xFF8B7CF6)
private val LightBackground = Color(0xFFF2F3F7)
private val LightText = Color(0xFF14181F)
private val LightPrimary = Color(0xFF6E5BEA)
private val DarkOnPrimary = Color(0xFF120F2B)
private val DarkContainer = Color(0xFF262B48)
private val DarkOnError = Color(0xFF2B0B0F)
private val LightContainer = Color(0xFFECE9FE)

internal fun colorScheme(dark: Boolean, tg: TgColors): ColorScheme = if (dark) {
    darkColorScheme(
        primary = DarkPrimary,
        onPrimary = DarkOnPrimary,
        primaryContainer = DarkContainer,
        onPrimaryContainer = tg.primaryLight,
        secondaryContainer = DarkContainer,
        onSecondaryContainer = tg.primaryLight,
        background = DarkBackground,
        onBackground = DarkText,
        surface = DarkBackground,
        onSurface = DarkText,
        surfaceVariant = tg.card2,
        onSurfaceVariant = tg.muted,
        surfaceContainerLowest = DarkBackground,
        surfaceContainerLow = tg.card,
        surfaceContainer = tg.card,
        surfaceContainerHigh = tg.card,
        surfaceContainerHighest = tg.card2,
        outline = tg.muted,
        outlineVariant = tg.divider,
        error = tg.closed,
        onError = DarkOnError,
        errorContainer = tg.closedBg,
        onErrorContainer = tg.closed
    )
} else {
    lightColorScheme(
        primary = LightPrimary,
        onPrimary = Color.White,
        primaryContainer = LightContainer,
        onPrimaryContainer = tg.primaryLight,
        secondaryContainer = LightContainer,
        onSecondaryContainer = tg.primaryLight,
        background = LightBackground,
        onBackground = LightText,
        surface = LightBackground,
        onSurface = LightText,
        surfaceVariant = tg.card2,
        onSurfaceVariant = tg.muted,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = tg.card,
        surfaceContainer = tg.card,
        surfaceContainerHigh = tg.card,
        surfaceContainerHighest = tg.card2,
        outline = tg.muted,
        outlineVariant = tg.divider,
        error = tg.closed,
        onError = Color.White,
        errorContainer = tg.closedBg,
        onErrorContainer = tg.closed
    )
}

val LocalTgColors = staticCompositionLocalOf { DarkTg }

/** Short access: `Tg.colors.open`, `Tg.scheme.primary`. */
object Tg {
    val colors: TgColors
        @Composable @ReadOnlyComposable
        get() = LocalTgColors.current

    val scheme: ColorScheme
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.colorScheme
}
