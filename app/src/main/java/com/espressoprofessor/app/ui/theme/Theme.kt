package com.espressoprofessor.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.espressoprofessor.app.data.local.entity.ThemeMode

val EspressoDarkColorScheme = darkColorScheme(
    primary = CremaGold,
    onPrimary = OnCremaGold,
    primaryContainer = CremaGoldContainer,
    onPrimaryContainer = OnCremaGoldContainer,
    secondary = CopperSecondary,
    onSecondary = OnCopper,
    secondaryContainer = CopperContainer,
    onSecondaryContainer = OnCopperContainer,
    tertiary = SageTertiary,
    onTertiary = OnSage,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = OnSageContainer,
    background = EspressoBg,
    onBackground = EspressoTextPrimary,
    surface = EspressoSurface,
    onSurface = EspressoTextPrimary,
    surfaceVariant = EspressoCardHigh,
    onSurfaceVariant = EspressoTextMuted,
    surfaceContainerLowest = EspressoBg,
    surfaceContainerLow = EspressoSurface,
    surfaceContainer = EspressoCard,
    surfaceContainerHigh = EspressoCardHigh,
    surfaceContainerHighest = EspressoCardHighest,
    outline = EspressoOutline,
    outlineVariant = EspressoOutlineVariant,
    error = EspressoError,
    onError = EspressoOnError,
    errorContainer = EspressoErrorContainer,
    onErrorContainer = EspressoOnErrorContainer
)

val EspressoLightColorScheme = lightColorScheme(
    primary = LattePrimary,
    onPrimary = LatteOnPrimary,
    primaryContainer = LattePrimaryContainer,
    onPrimaryContainer = LatteOnPrimaryContainer,
    secondary = LatteSecondary,
    onSecondary = LatteOnSecondary,
    secondaryContainer = LatteSecondaryContainer,
    onSecondaryContainer = LatteOnSecondaryContainer,
    tertiary = LatteTertiary,
    onTertiary = LatteOnTertiary,
    tertiaryContainer = LatteTertiaryContainer,
    onTertiaryContainer = LatteOnTertiaryContainer,
    background = LatteBg,
    onBackground = LatteTextPrimary,
    surface = LatteSurface,
    onSurface = LatteTextPrimary,
    surfaceVariant = LatteCardHigh,
    onSurfaceVariant = LatteTextMuted,
    surfaceContainerLowest = LatteBg,
    surfaceContainerLow = LatteSurface,
    surfaceContainer = LatteCard,
    surfaceContainerHigh = LatteCardHigh,
    surfaceContainerHighest = LatteCardHighest,
    outline = LatteOutline,
    outlineVariant = LatteOutlineVariant
)

val LocalIsDarkTheme = compositionLocalOf { true }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EspressoProfessorTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) EspressoDarkColorScheme else EspressoLightColorScheme

    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = EspressoShapes,
            typography = EspressoTypography,
            content = content
        )
    }
}
