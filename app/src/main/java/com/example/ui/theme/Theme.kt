package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.AppThemeMode

private fun buildDarkPalette(
    accent: Color,
    bg: Color,
    surfaceLow: Color,
    card: Color,
    cardElevated: Color,
    outline: Color
): ColorScheme {
    val accentContainer = lerp(card, accent, 0.24f)
    val onAccent = if (accent.luminance() > 0.62f) Color(0xFF141418) else Color.White
    return darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = lerp(Color.White, accent, 0.15f),
        secondary = lerp(accent, Color.White, 0.35f),
        onSecondary = Color(0xFF141418),
        secondaryContainer = cardElevated,
        onSecondaryContainer = CinemaTextPrimary,
        tertiary = IntroCyan,
        background = bg,
        onBackground = CinemaTextPrimary,
        surface = bg,
        onSurface = CinemaTextPrimary,
        surfaceVariant = cardElevated,
        onSurfaceVariant = CinemaTextSecondary,
        surfaceContainerLowest = lerp(bg, Color.Black, 0.35f),
        surfaceContainerLow = surfaceLow,
        surfaceContainer = card,
        surfaceContainerHigh = cardElevated,
        surfaceContainerHighest = lerp(cardElevated, Color.White, 0.08f),
        outline = outline,
        outlineVariant = lerp(outline, bg, 0.4f)
    )
}

private fun buildLightPalette(
    accent: Color,
    bg: Color,
    card: Color,
    cardElevated: Color,
    outline: Color,
    textPrimary: Color,
    textSecondary: Color
): ColorScheme {
    val accentContainer = lerp(Color.White, accent, 0.14f)
    val onAccent = if (accent.luminance() > 0.65f) Color(0xFF141418) else Color.White
    return lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = lerp(Color.Black, accent, 0.45f),
        secondary = lerp(accent, textSecondary, 0.4f),
        onSecondary = Color.White,
        secondaryContainer = cardElevated,
        onSecondaryContainer = textPrimary,
        background = bg,
        onBackground = textPrimary,
        surface = bg,
        onSurface = textPrimary,
        surfaceVariant = cardElevated,
        onSurfaceVariant = textSecondary,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(bg, cardElevated, 0.4f),
        surfaceContainer = card,
        surfaceContainerHigh = cardElevated,
        outline = outline,
        outlineVariant = lerp(outline, bg, 0.35f)
    )
}

@Immutable
data class FreeTubeExtraColors(
    val activePillBackground: Color,
    val activePillBorder: Color,
    val cardContainer: Color,
    val isDark: Boolean
)

val LocalFreeTubeExtraColors = staticCompositionLocalOf {
    FreeTubeExtraColors(
        activePillBackground = PlumPillFill,
        activePillBorder = PlumPillStroke,
        cardContainer = CinemaCardSurface,
        isDark = true
    )
}

@Composable
fun FreeTubeTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_CINEMA,
    accentColorArgb: Long = 0xFFFF0033L,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.DARK_CINEMA,
        AppThemeMode.OLED_BLACK,
        AppThemeMode.MIDNIGHT_INDIGO,
        AppThemeMode.FOREST_MOSS -> true
        AppThemeMode.LIGHT,
        AppThemeMode.WARM_CREAM -> false
        AppThemeMode.SYSTEM -> systemDark
    }

    val customAccent = Color(accentColorArgb.toInt())

    val tunedScheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            val dyn = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            // Keep explicit user custom accent if changed away from default or apply dynamic primary
            if (accentColorArgb != 0xFFFF0033L) {
                dyn.copy(
                    primary = customAccent,
                    primaryContainer = lerp(dyn.surfaceContainer, customAccent, 0.22f)
                )
            } else dyn
        }
        themeMode == AppThemeMode.OLED_BLACK -> buildDarkPalette(
            accent = customAccent,
            bg = OledBlack,
            surfaceLow = Color(0xFF060608),
            card = OledCardSurface,
            cardElevated = Color(0xFF18181D),
            outline = Color(0xFF282832)
        )
        themeMode == AppThemeMode.MIDNIGHT_INDIGO -> buildDarkPalette(
            accent = customAccent,
            bg = IndigoBlack,
            surfaceLow = IndigoSurface,
            card = IndigoCardSurface,
            cardElevated = IndigoCardElevated,
            outline = IndigoOutline
        )
        themeMode == AppThemeMode.FOREST_MOSS -> buildDarkPalette(
            accent = customAccent,
            bg = ForestBlack,
            surfaceLow = ForestSurface,
            card = ForestCardSurface,
            cardElevated = ForestCardElevated,
            outline = ForestOutline
        )
        themeMode == AppThemeMode.WARM_CREAM -> buildLightPalette(
            accent = customAccent,
            bg = WarmCanvas,
            card = WarmCardSurface,
            cardElevated = WarmCardElevated,
            outline = WarmOutline,
            textPrimary = WarmTextPrimary,
            textSecondary = WarmTextSecondary
        )
        useDark -> buildDarkPalette(
            accent = customAccent,
            bg = CinemaBlack,
            surfaceLow = CinemaSurface,
            card = CinemaCardSurface,
            cardElevated = CinemaCardElevated,
            outline = CinemaOutline
        )
        else -> buildLightPalette(
            accent = customAccent,
            bg = LightCanvas,
            card = LightCardSurface,
            cardElevated = LightCardElevated,
            outline = LightOutline,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary
        )
    }

    val extraColors = if (useDark) {
        FreeTubeExtraColors(
            activePillBackground = tunedScheme.primary.copy(alpha = 0.20f),
            activePillBorder = tunedScheme.primary.copy(alpha = 0.45f),
            cardContainer = tunedScheme.surfaceContainer,
            isDark = true
        )
    } else {
        FreeTubeExtraColors(
            activePillBackground = tunedScheme.primaryContainer,
            activePillBorder = tunedScheme.primary.copy(alpha = 0.35f),
            cardContainer = tunedScheme.surfaceContainer,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalFreeTubeExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = tunedScheme,
            typography = FreeTubeTypography,
            content = content
        )
    }
}
