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

private val ShanviDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = OnArcCyan,
    primaryContainer = DeepCyan,
    onPrimaryContainer = OnDeepCyan,
    secondary = AmberAlert,
    onSecondary = OnAmber,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = IceCyan,
    onTertiary = OnArcCyan,
    tertiaryContainer = SlateHudHigh,
    onTertiaryContainer = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = AbyssNavy,
    onSurface = TextPrimary,
    surfaceVariant = SlateHud,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = AbyssNavy,
    surfaceContainer = SlateHud,
    surfaceContainerHigh = SlateHudHigh,
    surfaceContainerHighest = SlateHudHighest,
    outline = HairlineCyan,
    outlineVariant = HairlineSubtle,
    error = CrimsonGuard,
    onError = OnCrimson,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer
)

val ShanviShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class ShanviExtendedColors(
    val online: Color = EmeraldOnline,
    val onlineContainer: Color = EmeraldContainer,
    val onOnlineContainer: Color = OnEmeraldContainer,
    val muted: Color = TextMuted,
    val coreIce: Color = IceCyan
)

val LocalShanviColors = staticCompositionLocalOf { ShanviExtendedColors() }

@Composable
fun ShanviTheme(
    content: @Composable () -> Unit
) {
    val extended = ShanviExtendedColors()
    CompositionLocalProvider(LocalShanviColors provides extended) {
        MaterialTheme(
            colorScheme = ShanviDarkColorScheme,
            typography = ShanviTypography,
            shapes = ShanviShapes,
            content = content
        )
    }
}
