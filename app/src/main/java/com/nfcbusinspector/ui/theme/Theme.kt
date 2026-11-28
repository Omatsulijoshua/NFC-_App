package com.nfcbusinspector.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = ForestGreenPrimary,
    onPrimary = ForestGreenOnPrimary,
    primaryContainer = ForestGreenContainer,
    onPrimaryContainer = ForestGreenOnContainer,
    secondary = CharcoalSecondary,
    onSecondary = CharcoalOnSecondary,
    secondaryContainer = CharcoalContainer,
    onSecondaryContainer = CharcoalOnContainer,
    tertiary = SlateTertiary,
    onTertiary = SlateOnTertiary,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = SlateOnContainer,
    background = NeutralBackground,
    onBackground = TextPrimaryCharcoal,
    surface = NeutralSurface,
    onSurface = TextPrimaryCharcoal,
    surfaceVariant = NeutralSurfaceVariant,
    onSurfaceVariant = TextSecondarySlate,
    outline = NeutralOutline,
    error = ErrorRed,
    errorContainer = ErrorContainerBg
)

@Composable
fun NfcBusInspectorTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = InspectorTypography,
        content = content
    )
}
