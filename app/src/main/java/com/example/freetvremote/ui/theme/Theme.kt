package com.example.freetvremote.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.example.freetvremote.model.ThemePreference

private val DarkColorScheme = darkColorScheme(
    primary = RemoteDarkPrimary,
    onPrimary = RemoteDarkOnPrimary,
    primaryContainer = RemoteDarkPrimaryContainer,
    onPrimaryContainer = RemoteDarkOnPrimaryContainer,
    secondary = RemoteDarkSecondary,
    onSecondary = RemoteDarkOnSecondary,
    secondaryContainer = RemoteDarkSecondaryContainer,
    onSecondaryContainer = RemoteDarkOnSecondaryContainer,
    tertiary = RemoteDarkTertiary,
    onTertiary = RemoteDarkOnTertiary,
    tertiaryContainer = RemoteDarkTertiaryContainer,
    onTertiaryContainer = RemoteDarkOnTertiaryContainer,
    background = RemoteDarkBackground,
    onBackground = RemoteDarkOnBackground,
    surface = RemoteDarkSurface,
    onSurface = RemoteDarkOnSurface,
    surfaceVariant = RemoteDarkSurfaceVariant,
    onSurfaceVariant = RemoteDarkOnSurfaceVariant,
    surfaceContainer = RemoteDarkSurfaceContainer,
    surfaceContainerHigh = RemoteDarkSurfaceContainerHigh,
    outline = RemoteDarkOutline,
    error = RemoteDarkError,
    onError = RemoteDarkOnError,
    errorContainer = RemoteDarkErrorContainer,
    onErrorContainer = RemoteDarkOnErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = RemoteLightPrimary,
    onPrimary = RemoteLightOnPrimary,
    primaryContainer = RemoteLightPrimaryContainer,
    onPrimaryContainer = RemoteLightOnPrimaryContainer,
    secondary = RemoteLightSecondary,
    onSecondary = RemoteLightOnSecondary,
    secondaryContainer = RemoteLightSecondaryContainer,
    onSecondaryContainer = RemoteLightOnSecondaryContainer,
    tertiary = RemoteLightTertiary,
    onTertiary = RemoteLightOnTertiary,
    tertiaryContainer = RemoteLightTertiaryContainer,
    onTertiaryContainer = RemoteLightOnTertiaryContainer,
    background = RemoteLightBackground,
    onBackground = RemoteLightOnBackground,
    surface = RemoteLightSurface,
    onSurface = RemoteLightOnSurface,
    surfaceVariant = RemoteLightSurfaceVariant,
    onSurfaceVariant = RemoteLightOnSurfaceVariant,
    surfaceContainer = RemoteLightSurfaceContainer,
    surfaceContainerHigh = RemoteLightSurfaceContainerHigh,
    outline = RemoteLightOutline,
    error = RemoteLightError,
    onError = RemoteLightOnError,
    errorContainer = RemoteLightErrorContainer,
    onErrorContainer = RemoteLightOnErrorContainer
)

@Composable
fun FreetvremoteTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
