package com.librasconnect.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LibrasLightColorScheme = lightColorScheme(
    primary = LibrasColors.AudioButtonContainer,
    onPrimary = LibrasColors.AudioButtonContent,
    background = LibrasColors.ScreenBackground,
    onBackground = LibrasColors.PrimaryInk,
    surface = LibrasColors.ScreenBackground,
    onSurface = LibrasColors.PrimaryInk,
    surfaceVariant = LibrasColors.SoftSurface,
    onSurfaceVariant = LibrasColors.SecondaryInk
)

@Composable
fun LibrasConnectTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LibrasLightColorScheme,
        typography = LibrasTypography,
        content = content
    )
}
