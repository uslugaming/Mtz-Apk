package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MtzExtendedColors(
    val border: Color,
    val borderSubtle: Color,
    val surfaceHigh: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val textTertiary: Color
)

val LocalMtzColors = staticCompositionLocalOf {
    MtzExtendedColors(
        border = ObsidianBorder,
        borderSubtle = ObsidianBorderSubtle,
        surfaceHigh = ObsidianSurfaceHigh,
        success = StatusSuccess,
        successContainer = StatusSuccessContainer,
        warning = StudioAmber,
        warningContainer = StudioAmberContainer,
        textTertiary = TextTertiary
    )
}

private val StudioDarkColorScheme = darkColorScheme(
    primary = HyperOrange,
    onPrimary = OnHyperOrange,
    primaryContainer = HyperOrangeContainer,
    onPrimaryContainer = HyperOrangeSoft,
    secondary = PrismTeal,
    onSecondary = OnPrismTeal,
    secondaryContainer = PrismTealContainer,
    onSecondaryContainer = PrismTeal,
    tertiary = StudioAmber,
    onTertiary = Color(0xFF281800),
    tertiaryContainer = StudioAmberContainer,
    onTertiaryContainer = StudioAmber,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2C364B),
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderSubtle,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer,
    onErrorContainer = StatusError
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MtzStudioTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = MtzExtendedColors(
        border = ObsidianBorder,
        borderSubtle = ObsidianBorderSubtle,
        surfaceHigh = ObsidianSurfaceHigh,
        success = StatusSuccess,
        successContainer = StatusSuccessContainer,
        warning = StudioAmber,
        warningContainer = StudioAmberContainer,
        textTertiary = TextTertiary
    )
    CompositionLocalProvider(LocalMtzColors provides extendedColors) {
        MaterialTheme(
            colorScheme = StudioDarkColorScheme,
            typography = Typography,
            shapes = StudioShapes,
            content = content
        )
    }
}

object MtzTheme {
    val extended: MtzExtendedColors
        @Composable get() = LocalMtzColors.current
}
