package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.config.AccentColorPreset

enum class ThemeMode(val key: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: LIGHT
    }
}

enum class TextSizePreset(val key: String, val scale: Float) {
    NORMAL("normal", 1.0f),
    LARGE("large", 1.15f);

    companion object {
        fun fromKey(key: String?): TextSizePreset = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

val GymShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun GymBookTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    accentPreset: AccentColorPreset = AccentColorPreset.BLUE,
    textSize: TextSizePreset = TextSizePreset.NORMAL,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = remember(isDark, accentPreset) {
        if (isDark) {
            darkColorScheme(
                primary = accentPreset.primary,
                onPrimary = Color.White,
                primaryContainer = accentPreset.primary.copy(alpha = 0.22f),
                onPrimaryContainer = Color(0xFFE5ECFA),
                secondary = GymSecondaryTextDark,
                onSecondary = Color.White,
                background = GymBackgroundDark,
                onBackground = GymBodyTextDark,
                surface = GymCardDark,
                onSurface = GymBodyTextDark,
                surfaceVariant = Color(0xFF252D3B),
                onSurfaceVariant = GymSecondaryTextDark,
                outline = GymBorderDark,
                error = GymError,
                onError = Color.White
            )
        } else {
            lightColorScheme(
                primary = accentPreset.primary,
                onPrimary = Color.White,
                primaryContainer = accentPreset.primaryContainer,
                onPrimaryContainer = accentPreset.onPrimaryContainer,
                secondary = GymNavyHeading,
                onSecondary = Color.White,
                background = GymBackgroundLight,
                onBackground = GymBodyTextLight,
                surface = GymCardWhite,
                onSurface = GymBodyTextLight,
                surfaceVariant = Color(0xFFEEF2F8),
                onSurfaceVariant = GymSecondaryTextLight,
                outline = GymBorderLight,
                error = GymError,
                onError = Color.White
            )
        }
    }

    val semanticColors = remember(isDark, accentPreset) {
        if (isDark) {
            GymSemanticColors(
                navyHeading = GymHeadingDark,
                cardBackground = GymCardDark,
                cardBorder = GymBorderDark,
                screenBackground = GymBackgroundDark,
                bodyText = GymBodyTextDark,
                secondaryText = GymSecondaryTextDark,
                success = Color(0xFF34C276),
                successTint = GymSuccessTintDark,
                warning = Color(0xFFF5A623),
                warningTint = GymWarningTintDark,
                error = Color(0xFFF06060),
                errorTint = GymErrorTintDark,
                accent = accentPreset.primary,
                accentPill = accentPreset.primary.copy(alpha = 0.24f),
                onAccentPill = Color(0xFFE5ECFA),
                isDark = true
            )
        } else {
            GymSemanticColors(
                navyHeading = GymNavyHeading,
                cardBackground = GymCardWhite,
                cardBorder = GymBorderLight,
                screenBackground = GymBackgroundLight,
                bodyText = GymBodyTextLight,
                secondaryText = GymSecondaryTextLight,
                success = GymSuccess,
                successTint = GymSuccessTint,
                warning = GymWarning,
                warningTint = GymWarningTint,
                error = GymError,
                errorTint = GymErrorTint,
                accent = accentPreset.primary,
                accentPill = accentPreset.primaryContainer,
                onAccentPill = accentPreset.onPrimaryContainer,
                isDark = false
            )
        }
    }

    val typography = remember(textSize) { buildGymTypography(textSize.scale) }

    CompositionLocalProvider(
        LocalGymColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = GymShapes,
            content = content
        )
    }
}
