package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MessMateLightColorScheme = lightColorScheme(
    primary = PrimaryCoral,
    onPrimary = NeutralWhite,
    primaryContainer = PrimaryCoralSoft,
    onPrimaryContainer = PrimaryCoralDark,
    secondary = SecondarySlate,
    onSecondary = NeutralWhite,
    secondaryContainer = SecondarySlateSoft,
    onSecondaryContainer = SecondarySlateDark,
    tertiary = SuccessEmerald,
    onTertiary = NeutralWhite,
    background = NeutralCanvas,
    onBackground = TextPrimary,
    surface = NeutralWhite,
    onSurface = TextPrimary,
    surfaceVariant = NeutralCanvas,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    outlineVariant = OutlineSubtle,
    error = DangerCrimson,
    onError = NeutralWhite,
    errorContainer = DangerSoft,
    onErrorContainer = DangerCrimson
)

val MessMateShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MessMateTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MessMateLightColorScheme,
        typography = Typography,
        shapes = MessMateShapes,
        content = content
    )
}
