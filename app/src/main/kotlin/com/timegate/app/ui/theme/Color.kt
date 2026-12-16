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

/** Colors Material has no role for. open = green (open, free, done), closed = red (blocked), warn = orange. */
@Immutable
data class TgColors(
    val card: Color,
    val card2: Color,
    val muted: Color,
    /** Text of controls that cannot be used now. */
    val disabled: Color,
    val track: Color,
    val divider: Color,
    /** Thin outline of cards. */
    val border: Color,
    val primaryLight: Color,
    val open: Color,
    val openBg: Color,
    val closed: Color,
    val closedBg: Color,
    val warn: Color,
    val warnBg: Color,
    /** Warm second color, for rare good news like a streak. */
    val accent: Color
)

internal val DarkTg = TgColors(
    card = Color(0xFF151D2E),
    card2 = Color(0xFF1E2839),
    muted = Color(0xFF98A4BA),
    disabled = Color(0xFF5D6880),
    track = Color(0xFF222C40),
    divider = Color(0xFF1F293B),
    border = Color(0xFF25314A),
    primaryLight = Color(0xFF9FE3DB),
    open = Color(0xFF7BD69A),
    openBg = Color(0xFF15301F),
    closed = Color(0xFFFF8B80),
    closedBg = Color(0xFF3A1D24),
    warn = Color(0xFFFFB25E),
    warnBg = Color(0xFF3A2817),
    accent = Color(0xFFE2C28E)
)

internal val LightTg = TgColors(
    card = Color(0xFFFFFFFF),
    card2 = Color(0xFFEEEBE4),
    muted = Color(0xFF556173),
    disabled = Color(0xFF9AA3B0),
    track = Color(0xFFE6E2DA),
    divider = Color(0xFFECE8E0),
    border = Color(0xFFE3DED4),
    primaryLight = Color(0xFF0B5C56),
    open = Color(0xFF1C7A3B),
    openBg = Color(0xFFE2F3E6),
    closed = Color(0xFFB42318),
    closedBg = Color(0xFFFCE8E6),
    warn = Color(0xFFA14D00),
    warnBg = Color(0xFFFDEBD8),
    accent = Color(0xFF8A5A1F)
)

private val DarkBackground = Color(0xFF0D1321)
private val DarkText = Color(0xFFE8EDF5)
private val DarkPrimary = Color(0xFF5CC8BE)
private val LightBackground = Color(0xFFF7F5F0)
private val LightText = Color(0xFF1E293B)
private val LightPrimary = Color(0xFF0F766E)
private val DarkOnPrimary = Color(0xFF05211E)
private val DarkContainer = Color(0xFF133A3D)
private val DarkOnError = Color(0xFF330B07)
private val LightContainer = Color(0xFFD6EEEA)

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
        outlineVariant = tg.border,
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
        outlineVariant = tg.border,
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
