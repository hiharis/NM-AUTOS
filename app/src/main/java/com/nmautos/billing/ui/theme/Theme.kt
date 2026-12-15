package com.nmautos.billing.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = PureWhite,
    primaryContainer = NavyContainer,
    onPrimaryContainer = NavyOnContainer,
    secondary = EmeraldSecondary,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldOnContainer,
    background = OffWhiteBg,
    onBackground = InkBlack,
    surface = PureWhite,
    onSurface = InkBlack,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = SlateDark,
    outline = BorderGray,
    outlineVariant = BorderLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = BlueLightPrimary,
    onPrimary = BlueDarkOnPrimary,
    primaryContainer = BlueDarkContainer,
    onPrimaryContainer = BlueLightOnContainer,
    secondary = EmeraldLightSecondary,
    onSecondary = EmeraldDarkOnSecondary,
    background = DarkBg,
    onBackground = CrispWhite,
    surface = DarkSurface,
    onSurface = CrispWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = SlateLight,
    outline = BorderLight,
    outlineVariant = BorderGray,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
)

@Composable
fun NMBillingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
