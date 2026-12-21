package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

@Immutable
data class KeyboardPalette(
    val boardBackground: Color,
    val keySurface: Color,
    val keyPressed: Color,
    val keyText: Color,
    val specialKeySurface: Color,
    val specialKeyText: Color,
    val keyBorder: Color,
    val accentSurface: Color,
    val accentText: Color,
    val shiftActiveSurface: Color,
    val shiftActiveText: Color,
    val success: Color,
    val successContainer: Color
)

val DarkKeyboardPalette = KeyboardPalette(
    boardBackground = Color(0xFF0A0D12),
    keySurface = Color(0xFF1D2430),
    keyPressed = Color(0xFF2E3A4D),
    keyText = InkLight,
    specialKeySurface = Color(0xFF141923),
    specialKeyText = InkLightMuted,
    keyBorder = Color(0xFF2C3647),
    accentSurface = CyanPrimary,
    accentText = Color(0xFF061621),
    shiftActiveSurface = AmberSecondary,
    shiftActiveText = Color(0xFF1F1300),
    success = EmeraldSuccess,
    successContainer = EmeraldContainer
)

val LightKeyboardPalette = KeyboardPalette(
    boardBackground = Color(0xFFE3E8F0),
    keySurface = Color(0xFFFFFFFF),
    keyPressed = Color(0xFFDBEAFE),
    keyText = InkDark,
    specialKeySurface = Color(0xFFD2DAE6),
    specialKeyText = InkDarkMuted,
    keyBorder = Color(0xFFC5CFDD),
    accentSurface = OceanPrimary,
    accentText = Color.White,
    shiftActiveSurface = WarmAmber,
    shiftActiveText = Color.White,
    success = DeepEmerald,
    successContainer = DeepEmeraldContainer
)

val LocalKeyboardPalette = staticCompositionLocalOf { DarkKeyboardPalette }

private val DarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = Color(0xFF042030),
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = AmberSecondary,
    onSecondary = Color(0xFF261700),
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = EmeraldSuccess,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldSuccess,
    error = RoseError,
    onError = Color(0xFF3F0714),
    errorContainer = RoseContainer,
    onErrorContainer = RoseError,
    background = ObsidianBg,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkLightMuted,
    surfaceContainerLowest = Color(0xFF090C10),
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = OceanPrimary,
    onPrimary = Color.White,
    primaryContainer = OceanContainer,
    onPrimaryContainer = OceanOnContainer,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberContainer,
    onSecondaryContainer = WarmAmberOnContainer,
    tertiary = DeepEmerald,
    onTertiary = Color.White,
    tertiaryContainer = DeepEmeraldContainer,
    onTertiaryContainer = DeepEmerald,
    error = DeepRose,
    onError = Color.White,
    errorContainer = DeepRoseContainer,
    onErrorContainer = DeepRose,
    background = PorcelainBg,
    onBackground = InkDark,
    surface = PorcelainSurface,
    onSurface = InkDark,
    surfaceVariant = PorcelainSurfaceElevated,
    onSurfaceVariant = InkDarkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PorcelainBg,
    surfaceContainer = PorcelainSurface,
    surfaceContainerHigh = PorcelainSurfaceElevated,
    surfaceContainerHighest = PorcelainSurfaceHighest,
    outline = PorcelainOutline,
    outlineVariant = PorcelainOutlineVariant
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun AtifiyahTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    applySystemBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val keyboardPalette = if (isDark) DarkKeyboardPalette else LightKeyboardPalette

    if (applySystemBars) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalKeyboardPalette provides keyboardPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
