package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ColorBorderSubtle = androidx.compose.ui.graphics.Color(0xFF283142)

private val ChessHelperDarkColorScheme = darkColorScheme(
    primary = TacticalBlue,
    onPrimary = InkPrimary,
    primaryContainer = TacticalBlueDim,
    onPrimaryContainer = TacticalBlueLight,
    secondary = EmeraldAccent,
    onSecondary = SlateVoid,
    secondaryContainer = EmeraldDeep,
    onSecondaryContainer = InkPrimary,
    tertiary = AggressiveAmber,
    onTertiary = SlateVoid,
    tertiaryContainer = AggressiveContainer,
    onTertiaryContainer = AggressiveAmber,
    background = SlateVoid,
    onBackground = InkPrimary,
    surface = SlateObsidian,
    onSurface = InkPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = SlateVoid,
    surfaceContainerLow = SlateObsidian,
    surfaceContainer = SlatePanel,
    surfaceContainerHigh = SlateCard,
    surfaceContainerHighest = SlateButton,
    outline = SlateOutline,
    outlineVariant = ColorBorderSubtle,
    error = CheckmateRed,
    onError = InkPrimary,
    errorContainer = CheckmateContainer,
    onErrorContainer = CheckmateRed
)

@Composable
fun ChessHelperTheme(
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ChessHelperDarkColorScheme,
        typography = buildAppTypography(isArabic = isArabic),
        content = content
    )
}
