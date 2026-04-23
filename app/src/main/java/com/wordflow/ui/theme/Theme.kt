package com.wordflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

enum class ThemeMode { LIGHT, DARK, MIDNIGHT }

private val LightColorScheme = lightColorScheme(
    background = LightBackground,
    surface = LightSurface,
    onBackground = LightOnBackground,
    onSurface = LightOnSurface,
    primary = PrimaryButton,
    error = DangerButton,
    outline = LightDivider
)

private val DarkColorScheme = darkColorScheme(
    background = DarkBackground,
    surface = DarkSurface,
    onBackground = DarkOnBackground,
    onSurface = DarkOnSurface,
    primary = PrimaryButton,
    error = DangerButton,
    outline = DarkDivider
)

private val MidnightColorScheme = darkColorScheme(
    background = MidnightBackground,
    surface = MidnightSurface,
    onBackground = MidnightOnBackground,
    onSurface = MidnightOnSurface,
    primary = PrimaryButton,
    error = DangerButton,
    outline = MidnightDivider
)

@Composable
fun WordFlowTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.MIDNIGHT -> MidnightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = WordFlowTypography,
        content = content
    )
}
