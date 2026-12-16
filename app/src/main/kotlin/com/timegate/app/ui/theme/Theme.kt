package com.timegate.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Navy and teal (dark), warm off-white, slate and teal (light).
 * One fixed palette on every Android version (no wallpaper colors).
 */
@Composable
fun TimeGateTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val tg = if (darkTheme) DarkTg else LightTg
    CompositionLocalProvider(LocalTgColors provides tg) {
        MaterialTheme(
            colorScheme = colorScheme(darkTheme, tg),
            typography = TgTypography,
            shapes = TgShapes,
            content = content
        )
    }
}
